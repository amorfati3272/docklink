package com.example.core.cast

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.service.quicksettings.TileService
import androidx.core.app.NotificationCompat
import com.example.DockLinkApplication
import com.example.MainActivity
import com.example.R
import com.example.core.system.CastReceiverTileService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Keeps DockLink's multi-protocol Cast Receiver (AirPlay / Chromecast DIAL / DLNA / Miracast)
 * reachable in the background when toggled from the Quick Settings tile or Hub UI.
 */
class CastReceiverForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observerJob: Job? = null
    private var seenRunning: Boolean = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as DockLinkApplication
        if (intent?.action == ACTION_STOP) {
            observerJob?.cancel()
            runCatching { app.castReceiverEngine.stop() }
            runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
            requestTileRefresh(this)
            stopSelf()
            return START_NOT_STICKY
        }

        if (!app.castReceiverEngine.state.value.running) {
            app.castReceiverEngine.start()
        }
        seenRunning = true
        val notification = buildNotification(app.castReceiverEngine.state.value)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        requestTileRefresh(this)
        observeEngine(app)
        return START_NOT_STICKY
    }

    private fun observeEngine(app: DockLinkApplication) {
        observerJob?.cancel()
        observerJob = serviceScope.launch {
            app.castReceiverEngine.state.collectLatest { st ->
                if (st.running) {
                    seenRunning = true
                    val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    nm.notify(NOTIFICATION_ID, buildNotification(st))
                    requestTileRefresh(this@CastReceiverForegroundService)
                } else if (seenRunning) {
                    runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
                    requestTileRefresh(this@CastReceiverForegroundService)
                    stopSelf()
                }
            }
        }
    }

    private fun buildNotification(state: CastReceiverState): Notification {
        val openPending = PendingIntent.getActivity(
            this,
            51,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopPending = PendingIntent.getService(
            this,
            52,
            Intent(this, CastReceiverForegroundService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val activeProtocols = state.protocolStatuses
            .filter { it.active }
            .joinToString(" · ") { it.protocol.shortBadge }
            .ifBlank { "AirPlay · Cast · DLNA" }
        val subtitle = buildString {
            append(activeProtocols)
            if (state.lanIp.isNotBlank()) {
                append(" (${state.lanIp})")
            }
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_docklink)
            .setContentTitle(getString(R.string.notification_cast_receiver_title, state.config.deviceName))
            .setContentText(subtitle)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setContentIntent(openPending)
            .addAction(0, getString(R.string.action_stop), stopPending)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.notification_channel_cast_receiver),
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    setShowBadge(false)
                }
            )
        }
    }

    override fun onDestroy() {
        observerJob?.cancel()
        serviceScope.cancel()
        requestTileRefresh(this)
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "docklink_cast_receiver"
        private const val NOTIFICATION_ID = 4086
        const val ACTION_START = "com.example.action.CAST_RECEIVER_START"
        const val ACTION_STOP = "com.example.action.CAST_RECEIVER_STOP"

        fun start(context: Context) {
            val intent = Intent(context, CastReceiverForegroundService::class.java).apply {
                action = ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.startService(Intent(context, CastReceiverForegroundService::class.java).apply {
                    action = ACTION_STOP
                })
            }
            requestTileRefresh(context)
        }

        fun requestTileRefresh(context: Context) {
            runCatching {
                TileService.requestListeningState(
                    context,
                    ComponentName(context, CastReceiverTileService::class.java)
                )
            }
        }
    }
}
