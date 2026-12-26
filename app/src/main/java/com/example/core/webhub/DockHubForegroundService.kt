package com.example.core.webhub

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R

/**
 * Keeps DockLink's active Web Hub, live video/audio stream, and Bluetooth HID sessions
 * responsive while docked or backgrounded using a Play-compliant foregroundServiceType="dataSync"
 * notification and a bounded partial wake lock.
 */
class DockHubForegroundService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            releaseWakeLock()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val port = intent?.getIntExtra(EXTRA_PORT, 8765) ?: 8765
        val customStatus = intent?.getStringExtra(EXTRA_STATUS_TEXT)?.takeIf { it.isNotBlank() }
        val needsWakeLock = intent?.getBooleanExtra(EXTRA_NEEDS_WAKELOCK, false) ?: false
        val statusText = customStatus ?: getString(R.string.notification_hub_text, port)
        createNotificationChannel()
        if (needsWakeLock) {
            acquireOrRefreshWakeLock()
        } else {
            releaseWakeLock()
        }

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            this.flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_docklink)
            .setContentTitle(getString(R.string.notification_hub_title))
            .setContentText(statusText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pendingIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        return START_NOT_STICKY
    }

    override fun onDestroy() {
        releaseWakeLock()
        super.onDestroy()
    }

    private fun acquireOrRefreshWakeLock() {
        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            val existing = wakeLock ?: pm.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "DockLink:SessionWakeLock"
            ).apply {
                setReferenceCounted(false)
                wakeLock = this
            }
            existing.acquire(WAKE_LOCK_TIMEOUT_MS)
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            wakeLock?.let { wl ->
                if (wl.isHeld) wl.release()
            }
            wakeLock = null
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_hub),
                NotificationManager.IMPORTANCE_LOW
            )
            nm.createNotificationChannel(channel)
        }
    }

    companion object {
        private const val CHANNEL_ID = "docklink_web_hub"
        private const val NOTIFICATION_ID = 4081
        private const val WAKE_LOCK_TIMEOUT_MS = 30L * 60L * 1000L
        const val ACTION_START = "com.example.action.START_HUB"
        const val ACTION_STOP = "com.example.action.STOP_HUB"
        const val EXTRA_PORT = "extra_port"
        const val EXTRA_STATUS_TEXT = "extra_status_text"
        const val EXTRA_NEEDS_WAKELOCK = "extra_needs_wakelock"

        fun start(context: Context, port: Int, needsWakeLock: Boolean = false) {
            val intent = Intent(context, DockHubForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_PORT, port)
                putExtra(EXTRA_NEEDS_WAKELOCK, needsWakeLock)
            }
            startServiceCompat(context, intent)
        }

        fun startSession(context: Context, statusText: String, needsWakeLock: Boolean = false) {
            val intent = Intent(context, DockHubForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_STATUS_TEXT, statusText)
                putExtra(EXTRA_NEEDS_WAKELOCK, needsWakeLock)
            }
            startServiceCompat(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, DockHubForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.startService(intent) }
        }

        private fun startServiceCompat(context: Context, intent: Intent) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }
    }
}
