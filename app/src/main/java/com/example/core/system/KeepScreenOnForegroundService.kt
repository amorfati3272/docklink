package com.example.core.system

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.service.quicksettings.TileService
import androidx.core.app.NotificationCompat
import com.example.R

enum class KeepScreenOnDuration(
    val minutes: Int,
    val shortLabel: String,
    val fullLabel: String
) {
    OFF(0, "Off", "Off"),
    MIN_30(30, "30 min", "30 minutes"),
    HOUR_1(60, "1 hour", "1 hour"),
    HOUR_2(120, "2 hours", "2 hours");

    val durationMs: Long get() = minutes * 60_000L

    fun next(): KeepScreenOnDuration = when (this) {
        OFF -> MIN_30
        MIN_30 -> HOUR_1
        HOUR_1 -> HOUR_2
        HOUR_2 -> OFF
    }

    companion object {
        fun fromMinutes(minutes: Int): KeepScreenOnDuration = when (minutes) {
            30 -> MIN_30
            60 -> HOUR_1
            120 -> HOUR_2
            else -> OFF
        }
    }
}

/**
 * Shared process-level state for the Keep Screen On Quick Settings tile and foreground service.
 */
object KeepScreenOnState {
    @Volatile var currentDuration: KeepScreenOnDuration = KeepScreenOnDuration.OFF
        private set
    @Volatile var expiresAtElapsedMs: Long = 0L
        private set

    fun isActive(): Boolean {
        if (currentDuration == KeepScreenOnDuration.OFF) return false
        if (SystemClock.elapsedRealtime() >= expiresAtElapsedMs) {
            clear()
            return false
        }
        return true
    }

    fun remainingMs(): Long {
        if (!isActive()) return 0L
        return (expiresAtElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
    }

    fun setActive(duration: KeepScreenOnDuration, totalDurationMs: Long = duration.durationMs) {
        if (duration == KeepScreenOnDuration.OFF || totalDurationMs <= 0L) {
            clear()
            return
        }
        currentDuration = duration
        expiresAtElapsedMs = SystemClock.elapsedRealtime() + totalDurationMs
    }

    fun clear() {
        currentDuration = KeepScreenOnDuration.OFF
        expiresAtElapsedMs = 0L
    }

    fun formatRemainingShort(): String {
        val remMs = remainingMs()
        if (remMs <= 0L) return "Off"
        val totalMin = ((remMs + 59_999L) / 60_000L).toInt().coerceAtLeast(1)
        val hours = totalMin / 60
        val mins = totalMin % 60
        return when {
            hours > 0 && mins == 0 -> "${hours}h left"
            hours > 0 -> "${hours}h ${mins}m"
            else -> "${mins}m left"
        }
    }
}

/**
 * Foreground service that reliably keeps the screen awake for 30 min, 1 hour, or 2 hours
 * when activated from the Quick Settings Keep Screen On tile. Automatically stops when the
 * countdown expires, when the user turns the screen off with the power button, or via the
 * notification Turn Off action.
 */
class KeepScreenOnForegroundService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var tickRunnable: Runnable? = null
    private var screenOffReceiverRegistered = false

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                stopKeepScreenOn()
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        registerScreenOffReceiver()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopKeepScreenOn()
                return START_NOT_STICKY
            }
            ACTION_EXTEND_30M -> {
                val extraMs = KeepScreenOnDuration.MIN_30.durationMs
                val newTotal = (KeepScreenOnState.remainingMs() + extraMs)
                    .coerceAtMost(KeepScreenOnDuration.HOUR_2.durationMs)
                val targetTier = when {
                    newTotal > KeepScreenOnDuration.HOUR_1.durationMs -> KeepScreenOnDuration.HOUR_2
                    newTotal > KeepScreenOnDuration.MIN_30.durationMs -> KeepScreenOnDuration.HOUR_1
                    else -> KeepScreenOnDuration.MIN_30
                }
                activateDuration(targetTier, newTotal)
                return START_NOT_STICKY
            }
            ACTION_START -> {
                val minutes = intent.getIntExtra(EXTRA_DURATION_MINUTES, KeepScreenOnDuration.MIN_30.minutes)
                val duration = KeepScreenOnDuration.fromMinutes(minutes)
                if (duration == KeepScreenOnDuration.OFF) {
                    stopKeepScreenOn()
                } else {
                    activateDuration(duration, duration.durationMs)
                }
                return START_NOT_STICKY
            }
            else -> {
                stopKeepScreenOn()
                return START_NOT_STICKY
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun activateDuration(duration: KeepScreenOnDuration, durationMs: Long) {
        KeepScreenOnState.setActive(duration, durationMs)
        releaseWakeLock()
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
        if (pm != null) {
            wakeLock = pm.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ON_AFTER_RELEASE,
                "DockLink:KeepScreenOn"
            ).apply {
                setReferenceCounted(false)
                acquire(durationMs + 5_000L)
            }
        }

        ensureNotificationChannel()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        scheduleCountdownTicks()
        requestTileRefresh(this)
    }

    private fun scheduleCountdownTicks() {
        tickRunnable?.let { mainHandler.removeCallbacks(it) }
        val runnable = object : Runnable {
            override fun run() {
                if (!KeepScreenOnState.isActive()) {
                    stopKeepScreenOn()
                    return
                }
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                nm?.notify(NOTIFICATION_ID, buildNotification())
                requestTileRefresh(this@KeepScreenOnForegroundService)
                mainHandler.postDelayed(this, 30_000L)
            }
        }
        tickRunnable = runnable
        mainHandler.postDelayed(runnable, 30_000L)
    }

    private fun stopKeepScreenOn() {
        tickRunnable?.let { mainHandler.removeCallbacks(it) }
        tickRunnable = null
        releaseWakeLock()
        KeepScreenOnState.clear()
        requestTileRefresh(this)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        }
        wakeLock = null
    }

    private fun registerScreenOffReceiver() {
        if (screenOffReceiverRegistered) return
        val filter = IntentFilter(Intent.ACTION_SCREEN_OFF)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(screenOffReceiver, filter, RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(screenOffReceiver, filter)
            }
            screenOffReceiverRegistered = true
        }
    }

    override fun onDestroy() {
        tickRunnable?.let { mainHandler.removeCallbacks(it) }
        tickRunnable = null
        releaseWakeLock()
        KeepScreenOnState.clear()
        if (screenOffReceiverRegistered) {
            runCatching { unregisterReceiver(screenOffReceiver) }
            screenOffReceiverRegistered = false
        }
        requestTileRefresh(this)
        super.onDestroy()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Keep Screen On",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Active countdown while Keep Screen On tile is enabled"
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val stopIntent = Intent(this, KeepScreenOnForegroundService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            101,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val extendIntent = Intent(this, KeepScreenOnForegroundService::class.java).apply {
            action = ACTION_EXTEND_30M
        }
        val extendPending = PendingIntent.getService(
            this,
            102,
            extendIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val remaining = KeepScreenOnState.formatRemainingShort()
        val presetLabel = KeepScreenOnState.currentDuration.shortLabel
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_docklink)
            .setContentTitle("Keep Screen On ($presetLabel)")
            .setContentText("$remaining · Auto-stops when screen turns off")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(0, "+30 min", extendPending)
            .addAction(0, "Turn Off", stopPending)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "docklink_keep_screen_on"
        private const val NOTIFICATION_ID = 4421
        private const val ACTION_START = "com.example.action.KEEP_SCREEN_ON_START"
        private const val ACTION_STOP = "com.example.action.KEEP_SCREEN_ON_STOP"
        private const val ACTION_EXTEND_30M = "com.example.action.KEEP_SCREEN_ON_EXTEND_30M"
        private const val EXTRA_DURATION_MINUTES = "duration_minutes"

        fun start(context: Context, duration: KeepScreenOnDuration) {
            if (duration == KeepScreenOnDuration.OFF) {
                stop(context)
                return
            }
            KeepScreenOnState.setActive(duration)
            val intent = Intent(context, KeepScreenOnForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_DURATION_MINUTES, duration.minutes)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            KeepScreenOnState.clear()
            val intent = Intent(context, KeepScreenOnForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.stopService(intent) }
            requestTileRefresh(context)
        }

        fun requestTileRefresh(context: Context) {
            runCatching {
                TileService.requestListeningState(
                    context,
                    ComponentName(context, KeepScreenOnTileService::class.java)
                )
            }
        }
    }
}
