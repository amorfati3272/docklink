package com.example.core.link

import android.Manifest
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Icon
import android.media.MediaMetadata
import android.media.projection.MediaProjectionManager
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.service.quicksettings.TileService
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.example.DockLinkApplication
import com.example.MainActivity
import com.example.R
import com.example.core.system.WifiAudioTileService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Play-compliant foreground service for DockLink Wi-Fi Audio streaming (Private TV Listening
 * receiver, Wireless Mic sender, and Android System Audio sender).
 *
 * Publishes an active platform [MediaSession] + [Notification.MediaStyle] so live Wi-Fi audio
 * streams appear directly inside Android's System Media Player (Quick Settings media card,
 * lock screen, and connected wearables) with Mute/Unmute and Stop controls.
 */
class WifiAudioForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var stateObserverJob: Job? = null
    private var mediaSession: MediaSession? = null
    private var artworkBitmap: Bitmap? = null
    private var lastNotificationSignature: String = ""
    private var seenActiveSession: Boolean = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        artworkBitmap = buildStreamArtworkBitmap()
        ensureMediaSession()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as DockLinkApplication
        when (intent?.action) {
            ACTION_STOP -> {
                stopStreamAndSelf(app)
                return START_NOT_STICKY
            }

            ACTION_TOGGLE_MUTE -> {
                val cur = app.wifiAudioBridge.state.value
                if (cur.isActive || cur.isStarting) {
                    app.wifiAudioBridge.setMuted(!cur.isMuted)
                    updateMediaPlayerAndNotification(app.wifiAudioBridge.state.value, force = true)
                    requestTileRefresh(this)
                } else {
                    stopStreamAndSelf(app)
                }
                return START_NOT_STICKY
            }

            ACTION_START_RECEIVER -> {
                val config = readConfigExtras(intent, defaultRole = WifiAudioRole.RECEIVE, defaultSource = WifiAudioSource.SYSTEM_AUDIO)
                seenActiveSession = false
                val initial = app.wifiAudioBridge.state.value.copy(
                    isActive = true,
                    isStarting = true,
                    role = WifiAudioRole.RECEIVE,
                    port = config.port,
                    sampleRateHz = config.sampleRateHz,
                    stereo = config.stereo,
                    isMuted = config.muted
                )
                startForegroundWithType(
                    notification = buildMediaNotification(initial),
                    serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                    } else {
                        0
                    }
                )
                app.wifiAudioBridge.startReceiver(config)
                startObservingAudioState(app)
                requestTileRefresh(this)
                return START_NOT_STICKY
            }

            ACTION_START_MIC -> {
                val hasMicPerm = ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (!hasMicPerm) {
                    Toast.makeText(
                        this,
                        "Grant microphone permission in DockLink to use Wireless Mic",
                        Toast.LENGTH_SHORT
                    ).show()
                    stopStreamAndSelf(app)
                    return START_NOT_STICKY
                }
                val config = readConfigExtras(intent, defaultRole = WifiAudioRole.SEND, defaultSource = WifiAudioSource.MICROPHONE)
                seenActiveSession = false
                val initial = app.wifiAudioBridge.state.value.copy(
                    isActive = true,
                    isStarting = true,
                    role = WifiAudioRole.SEND,
                    source = WifiAudioSource.MICROPHONE,
                    targetHost = config.targetHost,
                    port = config.port,
                    sampleRateHz = config.sampleRateHz,
                    stereo = config.stereo,
                    isMuted = config.muted
                )
                startForegroundWithType(
                    notification = buildMediaNotification(initial),
                    serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                    } else {
                        0
                    }
                )
                app.wifiAudioBridge.startMicSender(config)
                startObservingAudioState(app)
                requestTileRefresh(this)
                return START_NOT_STICKY
            }

            else -> {
                // Default ACTION_START: Android System Audio capture via MediaProjection
                val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                    ?: Activity.RESULT_CANCELED
                val projectionData: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent?.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent?.getParcelableExtra(EXTRA_RESULT_DATA)
                }
                if (resultCode != Activity.RESULT_OK || projectionData == null) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                val config = readConfigExtras(intent, defaultRole = WifiAudioRole.SEND, defaultSource = WifiAudioSource.SYSTEM_AUDIO)
                seenActiveSession = false
                val initial = app.wifiAudioBridge.state.value.copy(
                    isActive = true,
                    isStarting = true,
                    role = WifiAudioRole.SEND,
                    source = WifiAudioSource.SYSTEM_AUDIO,
                    targetHost = config.targetHost,
                    port = config.port,
                    sampleRateHz = config.sampleRateHz,
                    stereo = config.stereo,
                    isMuted = config.muted
                )
                startForegroundWithType(
                    notification = buildMediaNotification(initial),
                    serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                    } else {
                        0
                    }
                )

                val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
                val projection = runCatching { mpm?.getMediaProjection(resultCode, projectionData) }.getOrNull()
                if (projection == null) {
                    stopStreamAndSelf(app)
                    return START_NOT_STICKY
                }

                app.wifiAudioBridge.startSystemAudioSender(projection = projection, config = config)
                startObservingAudioState(app)
                requestTileRefresh(this)
                return START_NOT_STICKY
            }
        }
    }

    override fun onDestroy() {
        stateObserverJob?.cancel()
        serviceScope.cancel()
        releaseMediaSession()
        runCatching { (application as DockLinkApplication).wifiAudioBridge.stop() }
        artworkBitmap?.recycle()
        artworkBitmap = null
        requestTileRefresh(this)
        super.onDestroy()
    }

    private fun stopStreamAndSelf(app: DockLinkApplication) {
        stateObserverJob?.cancel()
        runCatching { app.wifiAudioBridge.stop() }
        releaseMediaSession()
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        requestTileRefresh(this)
        stopSelf()
    }

    private fun startForegroundWithType(notification: Notification, serviceType: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && serviceType != 0) {
            startForeground(NOTIFICATION_ID, notification, serviceType)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun startObservingAudioState(app: DockLinkApplication) {
        stateObserverJob?.cancel()
        stateObserverJob = serviceScope.launch {
            app.wifiAudioBridge.state.collectLatest { st ->
                if (st.isActive || st.isStarting) {
                    seenActiveSession = true
                    updateMediaPlayerAndNotification(st, force = false)
                } else if (seenActiveSession) {
                    // Stopped externally from UI or due to error
                    releaseMediaSession()
                    runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
                    requestTileRefresh(this@WifiAudioForegroundService)
                    stopSelf()
                }
            }
        }
    }

    private fun ensureMediaSession(): MediaSession {
        mediaSession?.let { return it }
        val app = application as DockLinkApplication
        return MediaSession(this, "DockLinkWifiAudio").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    app.wifiAudioBridge.setMuted(false)
                    updateMediaPlayerAndNotification(app.wifiAudioBridge.state.value, force = true)
                    requestTileRefresh(this@WifiAudioForegroundService)
                }

                override fun onPause() {
                    app.wifiAudioBridge.setMuted(true)
                    updateMediaPlayerAndNotification(app.wifiAudioBridge.state.value, force = true)
                    requestTileRefresh(this@WifiAudioForegroundService)
                }

                override fun onStop() {
                    stopStreamAndSelf(app)
                }

                override fun onCustomAction(action: String, extras: Bundle?) {
                    if (action == CUSTOM_ACTION_STOP_STREAM) {
                        stopStreamAndSelf(app)
                    }
                }
            })
            isActive = true
            mediaSession = this
        }
    }

    private fun releaseMediaSession() {
        runCatching {
            mediaSession?.let { session ->
                session.setPlaybackState(
                    PlaybackState.Builder()
                        .setState(PlaybackState.STATE_STOPPED, 0L, 0f)
                        .build()
                )
                session.isActive = false
                session.release()
            }
        }
        mediaSession = null
    }

    private fun updateMediaPlayerAndNotification(state: WifiAudioState, force: Boolean) {
        val kbpsBucket = (state.kbps / 32) * 32
        val sig = "${state.role}|${state.source}|${state.isMuted}|${state.remotePeerIp}|${state.targetHost}|${state.localIp}|${state.port}|${state.sampleRateHz}|${state.stereo}|$kbpsBucket"
        if (!force && sig == lastNotificationSignature) return
        lastNotificationSignature = sig

        val notification = buildMediaNotification(state)
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, notification)
        requestTileRefresh(this)
    }

    private fun buildMediaNotification(state: WifiAudioState): Notification {
        val session = ensureMediaSession()
        val title = formatStreamTitle(state)
        val subtitle = formatStreamSubtitle(state)
        val channelFormat = if (state.stereo) "Stereo" else "Mono"
        val rateKhz = if (state.sampleRateHz % 1000 == 0) {
            "${state.sampleRateHz / 1000} kHz"
        } else {
            String.format(java.util.Locale.US, "%.1f kHz", state.sampleRateHz / 1000f)
        }

        // Sync MediaMetadata so Android's System Media Player card shows rich title, artist, and artwork
        val metaBuilder = MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, subtitle)
            .putString(MediaMetadata.METADATA_KEY_ALBUM, "DockLink · $rateKhz $channelFormat")
        artworkBitmap?.let { art ->
            metaBuilder.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, art)
            metaBuilder.putBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON, art)
        }
        session.setMetadata(metaBuilder.build())

        // Sync PlaybackState so Android 13+ System Media Player shows Play/Pause (Unmute/Mute) + Stop
        val playbackStateValue = if (state.isMuted) {
            PlaybackState.STATE_PAUSED
        } else {
            PlaybackState.STATE_PLAYING
        }
        val playbackActions = PlaybackState.ACTION_PLAY_PAUSE or
            PlaybackState.ACTION_STOP or
            if (state.isMuted) PlaybackState.ACTION_PLAY else PlaybackState.ACTION_PAUSE
        val stopCustomAction = PlaybackState.CustomAction.Builder(
            CUSTOM_ACTION_STOP_STREAM,
            getString(R.string.action_stop),
            R.drawable.ic_media_stop
        ).build()
        session.setPlaybackState(
            PlaybackState.Builder()
                .setActions(playbackActions)
                .setState(playbackStateValue, PlaybackState.PLAYBACK_POSITION_UNKNOWN, if (state.isMuted) 0f else 1f)
                .addCustomAction(stopCustomAction)
                .build()
        )

        val openPending = PendingIntent.getActivity(
            this,
            11,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val toggleMutePending = PendingIntent.getService(
            this,
            13,
            Intent(this, WifiAudioForegroundService::class.java).apply { action = ACTION_TOGGLE_MUTE },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopPending = PendingIntent.getService(
            this,
            12,
            Intent(this, WifiAudioForegroundService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val muteIconRes = if (state.isMuted) R.drawable.ic_media_volume_up else R.drawable.ic_media_volume_off
        val muteLabel = if (state.isMuted) getString(R.string.action_unmute) else getString(R.string.action_mute)

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        val mediaStyle = Notification.MediaStyle()
            .setMediaSession(session.sessionToken)
            .setShowActionsInCompactView(0, 1)

        builder
            .setSmallIcon(R.drawable.ic_stat_docklink)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setSubText(getString(R.string.notification_wifi_audio_subtext))
            .setCategory(Notification.CATEGORY_TRANSPORT)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setContentIntent(openPending)
            .setDeleteIntent(stopPending)
            .setStyle(mediaStyle)
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, muteIconRes),
                    muteLabel,
                    toggleMutePending
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, R.drawable.ic_media_stop),
                    getString(R.string.action_stop),
                    stopPending
                ).build()
            )

        artworkBitmap?.let { builder.setLargeIcon(it) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder.setColorized(true)
        }
        builder.setColor(Color.parseColor("#2B2620"))
        return builder.build()
    }

    private fun formatStreamTitle(state: WifiAudioState): String {
        val base = when {
            state.role == WifiAudioRole.RECEIVE -> getString(R.string.notification_wifi_audio_title_listen)
            state.source == WifiAudioSource.MICROPHONE -> getString(R.string.notification_wifi_audio_title_mic)
            else -> getString(R.string.notification_wifi_audio_title)
        }
        return if (state.isMuted) "$base · Muted" else base
    }

    private fun formatStreamSubtitle(state: WifiAudioState): String {
        val rateKhz = if (state.sampleRateHz % 1000 == 0) {
            "${state.sampleRateHz / 1000}kHz"
        } else {
            String.format(java.util.Locale.US, "%.1fkHz", state.sampleRateHz / 1000f)
        }
        val kbpsPart = if (state.kbps > 0) " · ${state.kbps} kbps" else ""
        return if (state.role == WifiAudioRole.RECEIVE) {
            val peer = state.remotePeerIp.ifBlank {
                state.localIp.ifBlank { "UDP" }
            }
            if (state.remotePeerIp.isNotBlank()) {
                "From $peer · $rateKhz$kbpsPart"
            } else {
                "Listening on $peer:${state.port} · $rateKhz"
            }
        } else {
            val dest = state.targetHost.ifBlank { "LAN" }
            "To $dest:${state.port} · $rateKhz$kbpsPart"
        }
    }

    /**
     * Generates a sleek 512x512 artwork tile for Android's System Media Player card so
     * Material You extracts a warm, cohesive palette and displays the DockLink emblem cleanly.
     */
    private fun buildStreamArtworkBitmap(): Bitmap {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                size.toFloat(),
                size.toFloat(),
                intArrayOf(
                    Color.parseColor("#1D1B18"),
                    Color.parseColor("#352C20"),
                    Color.parseColor("#543F22")
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), bgPaint)

        // Subtle concentric acoustic wave rings
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.parseColor("#29FFD479")
            strokeWidth = 4f
        }
        val cx = size / 2f
        val cy = size / 2f
        canvas.drawCircle(cx, cy, 132f, ringPaint)
        ringPaint.color = Color.parseColor("#1CFFD479")
        canvas.drawCircle(cx, cy, 176f, ringPaint)
        ringPaint.color = Color.parseColor("#12FFD479")
        canvas.drawCircle(cx, cy, 216f, ringPaint)

        // Warm glowing center medallion
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFF6E0")
        }
        canvas.drawCircle(cx, cy, 108f, badgePaint)

        // Draw DockLink duckling emblem inside medallion
        runCatching {
            val fg = BitmapFactory.decodeResource(resources, R.drawable.ic_duckling_icon_fg)
            if (fg != null) {
                val inset = 154f
                val dst = RectF(inset, inset, size - inset, size - inset)
                canvas.drawBitmap(fg, null, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                fg.recycle()
            }
        }
        return bmp
    }

    private fun readConfigExtras(
        intent: Intent?,
        defaultRole: WifiAudioRole,
        defaultSource: WifiAudioSource
    ): WifiAudioConfig {
        val targetHost = intent?.getStringExtra(EXTRA_TARGET_HOST).orEmpty()
        val port = intent?.getIntExtra(EXTRA_PORT, WifiAudioPacketCodec.DEFAULT_PORT)
            ?: WifiAudioPacketCodec.DEFAULT_PORT
        val sampleRateHz = intent?.getIntExtra(EXTRA_SAMPLE_RATE, 48_000) ?: 48_000
        val stereo = intent?.getBooleanExtra(EXTRA_STEREO, true) ?: true
        val lowLatency = intent?.getBooleanExtra(EXTRA_LOW_LATENCY, true) ?: true
        val gainPct = intent?.getIntExtra(EXTRA_GAIN_PCT, 100) ?: 100
        val delayMs = intent?.getIntExtra(EXTRA_DELAY_MS, WifiAudioPacketCodec.DEFAULT_DELAY_MS)
            ?: WifiAudioPacketCodec.DEFAULT_DELAY_MS
        val muted = intent?.getBooleanExtra(EXTRA_MUTED, false) ?: false
        return WifiAudioConfig(
            role = defaultRole,
            source = defaultSource,
            targetHost = targetHost,
            port = port,
            sampleRateHz = sampleRateHz,
            stereo = stereo,
            gainPct = gainPct,
            muted = muted,
            lowLatency = lowLatency,
            delayMs = WifiAudioPacketCodec.clampDelayMs(delayMs)
        )
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_wifi_audio),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            nm.createNotificationChannel(channel)
        }
    }

    companion object {
        private const val CHANNEL_ID = "docklink_wifi_audio"
        private const val NOTIFICATION_ID = 4083
        const val ACTION_START = "com.example.action.START_WIFI_AUDIO"
        const val ACTION_START_RECEIVER = "com.example.action.START_WIFI_AUDIO_RECEIVER"
        const val ACTION_START_MIC = "com.example.action.START_WIFI_AUDIO_MIC"
        const val ACTION_TOGGLE_MUTE = "com.example.action.TOGGLE_WIFI_AUDIO_MUTE"
        const val ACTION_STOP = "com.example.action.STOP_WIFI_AUDIO"
        private const val CUSTOM_ACTION_STOP_STREAM = "com.example.media.STOP_WIFI_AUDIO"
        private const val EXTRA_RESULT_CODE = "extra_result_code"
        private const val EXTRA_RESULT_DATA = "extra_result_data"
        private const val EXTRA_TARGET_HOST = "extra_target_host"
        private const val EXTRA_PORT = "extra_port"
        private const val EXTRA_SAMPLE_RATE = "extra_sample_rate"
        private const val EXTRA_STEREO = "extra_stereo"
        private const val EXTRA_LOW_LATENCY = "extra_low_latency"
        private const val EXTRA_GAIN_PCT = "extra_gain_pct"
        private const val EXTRA_DELAY_MS = "extra_delay_ms"
        private const val EXTRA_MUTED = "extra_muted"

        fun start(context: Context, resultCode: Int, data: Intent, config: WifiAudioConfig) {
            val intent = Intent(context, WifiAudioForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, data)
                putConfigExtras(config)
            }
            startForegroundCompat(context, intent)
        }

        fun startReceiver(context: Context, config: WifiAudioConfig = WifiAudioConfig(role = WifiAudioRole.RECEIVE)) {
            val intent = Intent(context, WifiAudioForegroundService::class.java).apply {
                action = ACTION_START_RECEIVER
                putConfigExtras(config)
            }
            startForegroundCompat(context, intent)
        }

        fun startMicSender(context: Context, config: WifiAudioConfig) {
            val intent = Intent(context, WifiAudioForegroundService::class.java).apply {
                action = ACTION_START_MIC
                putConfigExtras(config)
            }
            startForegroundCompat(context, intent)
        }

        fun stop(context: Context) {
            runCatching {
                context.startService(Intent(context, WifiAudioForegroundService::class.java).apply {
                    action = ACTION_STOP
                })
            }
            requestTileRefresh(context)
        }

        fun requestTileRefresh(context: Context) {
            runCatching {
                TileService.requestListeningState(
                    context,
                    ComponentName(context, WifiAudioTileService::class.java)
                )
            }
        }

        private fun Intent.putConfigExtras(config: WifiAudioConfig) {
            putExtra(EXTRA_TARGET_HOST, config.targetHost)
            putExtra(EXTRA_PORT, config.port)
            putExtra(EXTRA_SAMPLE_RATE, config.sampleRateHz)
            putExtra(EXTRA_STEREO, config.stereo)
            putExtra(EXTRA_LOW_LATENCY, config.lowLatency)
            putExtra(EXTRA_GAIN_PCT, config.gainPct)
            putExtra(EXTRA_DELAY_MS, WifiAudioPacketCodec.clampDelayMs(config.delayMs))
            putExtra(EXTRA_MUTED, config.muted)
        }

        private fun startForegroundCompat(context: Context, intent: Intent) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }
}
