package com.example.core.system

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.hardware.input.InputManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.GestureDetector
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

enum class OledBlackoutMode(val id: String) {
    TOUCH_LOCK("touch_lock"),
    OVERLAY("overlay");

    companion object {
        fun fromId(raw: String?): OledBlackoutMode =
            entries.firstOrNull { it.id == raw } ?: TOUCH_LOCK
    }
}

data class OledBlackoutConfig(
    val mode: OledBlackoutMode = OledBlackoutMode.TOUCH_LOCK,
    val dimPercent: Int = 100,
    val overlayTouchLock: Boolean = true
) {
    val normalizedDimPercent: Int
        get() = dimPercent.coerceIn(10, 100)
}

object OledBlackoutPrefs {
    private const val PREFS_NAME = "docklink_oled_blackout_prefs"
    private const val KEY_MODE = "mode"
    private const val KEY_DIM_PERCENT = "dim_percent"
    private const val KEY_OVERLAY_TOUCH_LOCK = "overlay_touch_lock"

    private val _configFlow = MutableStateFlow(OledBlackoutConfig())
    val configFlow: StateFlow<OledBlackoutConfig> = _configFlow.asStateFlow()

    @Volatile
    private var loaded: Boolean = false

    fun load(context: Context): OledBlackoutConfig {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cfg = OledBlackoutConfig(
            mode = OledBlackoutMode.fromId(prefs.getString(KEY_MODE, OledBlackoutMode.TOUCH_LOCK.id)),
            dimPercent = prefs.getInt(KEY_DIM_PERCENT, 100).coerceIn(10, 100),
            overlayTouchLock = prefs.getBoolean(KEY_OVERLAY_TOUCH_LOCK, true)
        )
        loaded = true
        _configFlow.value = cfg
        return cfg
    }

    fun current(context: Context): OledBlackoutConfig =
        if (loaded) _configFlow.value else load(context)

    fun save(context: Context, config: OledBlackoutConfig): OledBlackoutConfig {
        val clean = config.copy(dimPercent = config.normalizedDimPercent)
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_MODE, clean.mode.id)
            .putInt(KEY_DIM_PERCENT, clean.dimPercent)
            .putBoolean(KEY_OVERLAY_TOUCH_LOCK, clean.overlayTouchLock)
            .apply()
        loaded = true
        _configFlow.value = clean
        return clean
    }
}

/**
 * Manages the optional `SYSTEM_ALERT_WINDOW` blackout / screen-dimmer overlay that draws directly
 * over whatever app is currently open without leaving or pausing it.
 */
object OledBlackoutOverlayController {
    private const val CHANNEL_ID = "docklink_screen_overlay"
    private const val NOTIFICATION_ID = 4429

    const val ACTION_STOP_OVERLAY = "com.example.action.STOP_OLED_OVERLAY"
    const val ACTION_TOGGLE_OVERLAY_LOCK = "com.example.action.TOGGLE_OLED_OVERLAY_LOCK"

    private val mainHandler = Handler(Looper.getMainLooper())
    private var overlayView: View? = null
    private var overlayLayoutParams: WindowManager.LayoutParams? = null
    private var hideHintRunnable: Runnable? = null

    @Volatile
    var isOverlayActive: Boolean = false
        private set

    @Volatile
    var activeDimPercent: Int = 100
        private set

    @Volatile
    var activeTouchLock: Boolean = true
        private set

    private val _isOverlayActiveFlow = MutableStateFlow(false)
    val isOverlayActiveFlow: StateFlow<Boolean> = _isOverlayActiveFlow.asStateFlow()

    fun canDrawOverlays(context: Context): Boolean =
        Settings.canDrawOverlays(context.applicationContext)

    fun createOverlayPermissionIntent(context: Context): Intent =
        Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun isAnyBlackoutActive(): Boolean = isOverlayActive || OledBlackoutActivity.isActive

    fun stopAny(context: Context) {
        if (isOverlayActive) stopOverlay(context)
        if (OledBlackoutActivity.isActive) OledBlackoutActivity.close(context)
        OledBlackoutActivity.requestTileRefresh(context)
    }

    fun startOverlay(
        context: Context,
        dimPercent: Int,
        touchLock: Boolean
    ): Boolean {
        val appCtx = context.applicationContext
        if (!canDrawOverlays(appCtx)) return false

        val cleanDim = dimPercent.coerceIn(10, 100)
        // 100% pure blackout always enables touch lock so accidental pocket taps are blocked.
        val effectiveTouchLock = if (cleanDim >= 100) true else touchLock

        if (OledBlackoutActivity.isActive) {
            OledBlackoutActivity.close(appCtx)
        }

        val action = Runnable {
            removeOverlayInternal(appCtx)
            val wm = appCtx.getSystemService(WindowManager::class.java) ?: return@Runnable
            val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            }

            val baseFlags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
            val flags = if (effectiveTouchLock) {
                baseFlags or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            } else {
                baseFlags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            }

            // On Android 12+, pass-through overlays must stay at or below the OS max obscuring opacity
            // so taps continue to pass cleanly to all apps and system dialogs underneath.
            val targetAlpha = if (effectiveTouchLock) {
                cleanDim / 100f
            } else {
                val maxSafe = resolveMaxPassThroughAlpha(appCtx)
                (cleanDim / 100f).coerceAtMost(maxSafe)
            }

            val lp = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                overlayType,
                flags,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                alpha = targetAlpha
                if (effectiveTouchLock && cleanDim >= 95) {
                    screenBrightness = 0.01f
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }

            val root = buildOverlayView(appCtx, cleanDim, effectiveTouchLock)
            val added = runCatching {
                wm.addView(root, lp)
                true
            }.getOrDefault(false)

            if (added) {
                overlayView = root
                overlayLayoutParams = lp
                isOverlayActive = true
                activeDimPercent = cleanDim
                activeTouchLock = effectiveTouchLock
                _isOverlayActiveFlow.value = true
                postOverlayNotification(appCtx, cleanDim, effectiveTouchLock)
                OledBlackoutActivity.requestTileRefresh(appCtx)
            }
        }

        if (Looper.myLooper() == Looper.getMainLooper()) {
            action.run()
        } else {
            mainHandler.post(action)
        }
        return true
    }

    fun stopOverlay(context: Context) {
        val appCtx = context.applicationContext
        val action = Runnable {
            removeOverlayInternal(appCtx)
            cancelOverlayNotification(appCtx)
            isOverlayActive = false
            _isOverlayActiveFlow.value = false
            OledBlackoutActivity.requestTileRefresh(appCtx)
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            action.run()
        } else {
            mainHandler.post(action)
        }
    }

    fun toggleActiveTouchLock(context: Context) {
        if (!isOverlayActive) return
        val nextLock = !activeTouchLock
        val updated = OledBlackoutPrefs.current(context).copy(
            mode = OledBlackoutMode.OVERLAY,
            dimPercent = if (!nextLock && activeDimPercent >= 100) 90 else activeDimPercent,
            overlayTouchLock = nextLock
        )
        OledBlackoutPrefs.save(context, updated)
        startOverlay(context, updated.dimPercent, updated.overlayTouchLock)
    }

    private fun resolveMaxPassThroughAlpha(context: Context): Float {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val im = context.getSystemService(InputManager::class.java)
            if (im != null) {
                return (im.maximumObscuringOpacityForTouch - 0.02f).coerceIn(0.50f, 0.78f)
            }
        }
        return 0.78f
    }

    private fun buildOverlayView(
        context: Context,
        dimPercent: Int,
        touchLock: Boolean
    ): View {
        val density = context.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density).roundToInt()

        val root = FrameLayout(context).apply {
            setBackgroundColor(Color.BLACK)
        }

        if (!touchLock) {
            // Pure pass-through dimmer: zero child chrome so underlying app stays crisp and unobstructed.
            return root
        }

        val hintBox = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(22), dp(16), dp(22), dp(16))
            background = GradientDrawable().apply {
                setColor(Color.argb(235, 20, 20, 20))
                cornerRadius = dp(20).toFloat()
            }
        }

        val clockView = TextView(context).apply {
            setTextColor(Color.rgb(156, 156, 156))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
            gravity = Gravity.CENTER
            text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        }
        val statusView = TextView(context).apply {
            setTextColor(Color.rgb(115, 115, 115))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            gravity = Gravity.CENTER
            text = if (dimPercent >= 100) {
                context.getString(R.string.oled_overlay_active_full)
            } else {
                context.getString(R.string.oled_overlay_active_dim_fmt, dimPercent)
            }
        }
        val hintView = TextView(context).apply {
            setTextColor(Color.rgb(96, 96, 96))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, 0)
            text = context.getString(R.string.oled_blackout_unlock_hint)
        }

        hintBox.addView(clockView)
        hintBox.addView(statusView)
        hintBox.addView(hintView)

        val boxLp = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER
        )
        root.addView(hintBox, boxLp)

        var pixelShiftStep = 0
        fun scheduleHintHide() {
            hideHintRunnable?.let { mainHandler.removeCallbacks(it) }
            val r = Runnable {
                hintBox.animate().alpha(0f).setDuration(260L).withEndAction {
                    hintBox.visibility = View.INVISIBLE
                }.start()
            }
            hideHintRunnable = r
            mainHandler.postDelayed(r, 2_200L)
        }

        fun wakeHint() {
            pixelShiftStep += 1
            clockView.text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
            val sx = ((pixelShiftStep % 5) - 2) * dp(14)
            val sy = (((pixelShiftStep / 5) % 5) - 2) * dp(18)
            hintBox.translationX = sx.toFloat()
            hintBox.translationY = sy.toFloat()
            hintBox.visibility = View.VISIBLE
            hintBox.animate().cancel()
            hintBox.alpha = 1f
            scheduleHintHide()
        }

        scheduleHintHide()

        val detector = GestureDetector(
            context,
            object : GestureDetector.SimpleOnGestureListener() {
                override fun onDown(e: MotionEvent): Boolean = true

                override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                    wakeHint()
                    return true
                }

                override fun onDoubleTap(e: MotionEvent): Boolean {
                    root.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    stopOverlay(context)
                    return true
                }

                override fun onLongPress(e: MotionEvent) {
                    root.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    stopOverlay(context)
                }
            }
        )

        root.setOnTouchListener { _, event ->
            detector.onTouchEvent(event)
            true
        }

        return root
    }

    private fun removeOverlayInternal(context: Context) {
        hideHintRunnable?.let { mainHandler.removeCallbacks(it) }
        hideHintRunnable = null
        val view = overlayView ?: return
        overlayView = null
        overlayLayoutParams = null
        val wm = context.getSystemService(WindowManager::class.java)
        runCatching { wm?.removeViewImmediate(view) }
    }

    private fun postOverlayNotification(
        context: Context,
        dimPercent: Int,
        touchLock: Boolean
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.oled_overlay_notif_channel),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                setShowBadge(false)
                enableLights(false)
                enableVibration(false)
            }
            nm.createNotificationChannel(channel)
        }

        val stopIntent = Intent(context, OledBlackoutActionReceiver::class.java).apply {
            action = ACTION_STOP_OVERLAY
        }
        val stopPi = PendingIntent.getBroadcast(
            context,
            4430,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleLockIntent = Intent(context, OledBlackoutActionReceiver::class.java).apply {
            action = ACTION_TOGGLE_OVERLAY_LOCK
        }
        val toggleLockPi = PendingIntent.getBroadcast(
            context,
            4431,
            toggleLockIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (dimPercent >= 100) {
            context.getString(R.string.oled_overlay_notif_title_full)
        } else {
            context.getString(R.string.oled_overlay_notif_title_dim_fmt, dimPercent)
        }
        val body = if (touchLock) {
            context.getString(R.string.oled_overlay_notif_body_locked)
        } else {
            context.getString(R.string.oled_overlay_notif_body_passthrough)
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tile_oled_blackout)
            .setContentTitle(title)
            .setContentText(body)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(stopPi)
            .addAction(0, context.getString(R.string.action_turn_off), stopPi)
            .addAction(
                0,
                context.getString(
                    if (touchLock) R.string.oled_action_passthrough else R.string.oled_action_lock_touch
                ),
                toggleLockPi
            )
            .build()

        runCatching { nm.notify(NOTIFICATION_ID, notification) }
    }

    private fun cancelOverlayNotification(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        runCatching { nm?.cancel(NOTIFICATION_ID) }
    }
}

class OledBlackoutActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            OledBlackoutOverlayController.ACTION_STOP_OVERLAY -> {
                OledBlackoutOverlayController.stopOverlay(context)
            }
            OledBlackoutOverlayController.ACTION_TOGGLE_OVERLAY_LOCK -> {
                OledBlackoutOverlayController.toggleActiveTouchLock(context)
            }
        }
    }
}
