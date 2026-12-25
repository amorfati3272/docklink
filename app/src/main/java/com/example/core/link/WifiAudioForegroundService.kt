package com.example.core.link

import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.DockLinkApplication
import com.example.MainActivity
import com.example.R

/**
 * Play-compliant `foregroundServiceType="mediaProjection"` service owning the `MediaProjection`
 * token when streaming Android system audio over Wi-Fi from Link → Sound & Media.
 */
class WifiAudioForegroundService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as DockLinkApplication
        if (intent?.action == ACTION_STOP) {
            app.wifiAudioBridge.stop()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED) ?: Activity.RESULT_CANCELED
        val projectionData: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent?.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent?.getParcelableExtra(EXTRA_RESULT_DATA)
        }
        val targetHost = intent?.getStringExtra(EXTRA_TARGET_HOST).orEmpty()
        val port = intent?.getIntExtra(EXTRA_PORT, WifiAudioPacketCodec.DEFAULT_PORT) ?: WifiAudioPacketCodec.DEFAULT_PORT
        val sampleRateHz = intent?.getIntExtra(EXTRA_SAMPLE_RATE, 48_000) ?: 48_000
        val stereo = intent?.getBooleanExtra(EXTRA_STEREO, true) ?: true
        val lowLatency = intent?.getBooleanExtra(EXTRA_LOW_LATENCY, true) ?: true
        val gainPct = intent?.getIntExtra(EXTRA_GAIN_PCT, 100) ?: 100
        val delayMs = intent?.getIntExtra(EXTRA_DELAY_MS, WifiAudioPacketCodec.DEFAULT_DELAY_MS)
            ?: WifiAudioPacketCodec.DEFAULT_DELAY_MS

        if (resultCode != Activity.RESULT_OK || projectionData == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        createNotificationChannel()
        val openPending = PendingIntent.getActivity(
            this,
            11,
            Intent(this, MainActivity::class.java).apply { this.flags = Intent.FLAG_ACTIVITY_SINGLE_TOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopPending = PendingIntent.getService(
            this,
            12,
            Intent(this, WifiAudioForegroundService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.notification_wifi_audio_title))
            .setContentText(getString(R.string.notification_wifi_audio_text, targetHost, port))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openPending)
            .addAction(0, getString(R.string.action_stop), stopPending)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
        val projection = runCatching { mpm?.getMediaProjection(resultCode, projectionData) }.getOrNull()
        if (projection == null) {
            app.wifiAudioBridge.stop()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        app.wifiAudioBridge.startSystemAudioSender(
            projection = projection,
            config = WifiAudioConfig(
                role = WifiAudioRole.SEND,
                source = WifiAudioSource.SYSTEM_AUDIO,
                targetHost = targetHost,
                port = port,
                sampleRateHz = sampleRateHz,
                stereo = stereo,
                gainPct = gainPct,
                lowLatency = lowLatency,
                delayMs = WifiAudioPacketCodec.clampDelayMs(delayMs)
            )
        )
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        runCatching { (application as DockLinkApplication).wifiAudioBridge.stop() }
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.notification_channel_wifi_audio),
                    NotificationManager.IMPORTANCE_LOW
                )
            )
        }
    }

    companion object {
        private const val CHANNEL_ID = "docklink_wifi_audio"
        private const val NOTIFICATION_ID = 4083
        const val ACTION_START = "com.example.action.START_WIFI_AUDIO"
        const val ACTION_STOP = "com.example.action.STOP_WIFI_AUDIO"
        private const val EXTRA_RESULT_CODE = "extra_result_code"
        private const val EXTRA_RESULT_DATA = "extra_result_data"
        private const val EXTRA_TARGET_HOST = "extra_target_host"
        private const val EXTRA_PORT = "extra_port"
        private const val EXTRA_SAMPLE_RATE = "extra_sample_rate"
        private const val EXTRA_STEREO = "extra_stereo"
        private const val EXTRA_LOW_LATENCY = "extra_low_latency"
        private const val EXTRA_GAIN_PCT = "extra_gain_pct"
        private const val EXTRA_DELAY_MS = "extra_delay_ms"

        fun start(context: Context, resultCode: Int, data: Intent, config: WifiAudioConfig) {
            val intent = Intent(context, WifiAudioForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, data)
                putExtra(EXTRA_TARGET_HOST, config.targetHost)
                putExtra(EXTRA_PORT, config.port)
                putExtra(EXTRA_SAMPLE_RATE, config.sampleRateHz)
                putExtra(EXTRA_STEREO, config.stereo)
                putExtra(EXTRA_LOW_LATENCY, config.lowLatency)
                putExtra(EXTRA_GAIN_PCT, config.gainPct)
                putExtra(EXTRA_DELAY_MS, WifiAudioPacketCodec.clampDelayMs(config.delayMs))
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.startService(Intent(context, WifiAudioForegroundService::class.java).apply {
                    action = ACTION_STOP
                })
            }
        }
    }
}
