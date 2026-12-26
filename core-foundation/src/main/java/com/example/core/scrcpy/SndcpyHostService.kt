package com.example.core.scrcpy

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.LocalServerSocket
import android.net.LocalSocket
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Process
import androidx.annotation.RequiresApi
import com.example.core.foundation.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedOutputStream

data class SndcpyHostState(
    val isSupported: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q,
    val isRunning: Boolean = false,
    val isClientConnected: Boolean = false,
    val bytesSent: Long = 0L,
    val statusDetail: String = "Standby",
    val error: String? = null
)

object SndcpyHostRuntime {
    private val _state = MutableStateFlow(SndcpyHostState())
    val state: StateFlow<SndcpyHostState> = _state.asStateFlow()

    internal fun update(transform: (SndcpyHostState) -> SndcpyHostState) {
        _state.update(transform)
    }

    internal fun resetIdle(error: String? = null) {
        _state.value = SndcpyHostState(
            isSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q,
            isRunning = false,
            isClientConnected = false,
            bytesSent = 0L,
            statusDetail = if (error.isNullOrBlank()) "Standby" else error,
            error = error
        )
    }
}

/**
 * Embedded `sndcpy`-compatible internal audio server hosted directly inside DockLink.
 *
 * Binds `localabstract:sndcpy` (`LocalServerSocket("sndcpy")`) and captures Android 10+ (API 29+)
 * playback audio via `AudioPlaybackCaptureConfiguration` at 48 kHz 16-bit LE stereo PCM so another
 * DockLink / Dock Scrcpy device or desktop `sndcpy` client can stream internal audio over ADB
 * without installing a separate `com.rom1v.sndcpy` APK.
 */
class SndcpyHostService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile private var serverJob: Job? = null
    @Volatile private var serverSocket: LocalServerSocket? = null
    @Volatile private var activeClient: LocalSocket? = null
    @Volatile private var audioRecord: AudioRecord? = null
    @Volatile private var mediaProjection: MediaProjection? = null
    @Volatile private var projectionCallback: MediaProjection.Callback? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopServerAndSelf()
            return START_NOT_STICKY
        }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            SndcpyHostRuntime.resetIdle("Embedded sndcpy host requires Android 10 (API 29+)")
            stopSelf()
            return START_NOT_STICKY
        }

        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
            ?: Activity.RESULT_CANCELED
        val projectionData: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent?.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent?.getParcelableExtra(EXTRA_RESULT_DATA)
        }

        if (resultCode != Activity.RESULT_OK || projectionData == null) {
            SndcpyHostRuntime.resetIdle("MediaProjection permission not granted")
            stopSelf()
            return START_NOT_STICKY
        }

        createNotificationChannel()
        val notification = buildNotification()
        startForeground(
            NOTIFICATION_ID,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
        )

        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
        val projection = runCatching { mpm?.getMediaProjection(resultCode, projectionData) }.getOrNull()
        if (projection == null) {
            SndcpyHostRuntime.resetIdle("MediaProjection unavailable on this device")
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        stopStreamingResourcesOnly()
        mediaProjection = projection
        val callback = object : MediaProjection.Callback() {
            override fun onStop() {
                stopServerAndSelf()
            }
        }
        projectionCallback = callback
        projection.registerCallback(callback, Handler(Looper.getMainLooper()))

        startCaptureLoop(projection)
        return START_NOT_STICKY
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    @SuppressLint("MissingPermission")
    private fun startCaptureLoop(projection: MediaProjection) {
        serverJob?.cancel()
        serverJob = scope.launch {
            var openedServer: LocalServerSocket? = null
            try {
                openedServer = LocalServerSocket(SOCKET_NAME)
                serverSocket = openedServer
                SndcpyHostRuntime.update {
                    it.copy(
                        isRunning = true,
                        isClientConnected = false,
                        bytesSent = 0L,
                        statusDetail = "Listening on localabstract:$SOCKET_NAME (48 kHz PCM)",
                        error = null
                    )
                }

                while (isActive) {
                    val client = openedServer.accept() ?: break
                    activeClient = client
                    SndcpyHostRuntime.update {
                        it.copy(
                            isRunning = true,
                            isClientConnected = true,
                            statusDetail = "Streaming 48 kHz stereo PCM over localabstract:$SOCKET_NAME",
                            error = null
                        )
                    }
                    streamPlaybackToClient(projection, client)
                    runCatching { client.close() }
                    if (activeClient === client) activeClient = null
                    if (isActive) {
                        SndcpyHostRuntime.update {
                            it.copy(
                                isClientConnected = false,
                                statusDetail = "Waiting for client on localabstract:$SOCKET_NAME"
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                if (isActive) {
                    SndcpyHostRuntime.resetIdle(e.message ?: "sndcpy socket error")
                }
            } finally {
                runCatching { openedServer?.close() }
                if (serverSocket === openedServer) serverSocket = null
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    @SuppressLint("MissingPermission")
    private fun streamPlaybackToClient(projection: MediaProjection, client: LocalSocket) {
        val sampleRate = SAMPLE_RATE_HZ
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(3840)

        val captureConfig = AudioPlaybackCaptureConfiguration.Builder(projection)
            .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
            .addMatchingUsage(AudioAttributes.USAGE_GAME)
            .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
            .excludeUid(Process.myUid())
            .build()

        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_IN_STEREO)
            .build()

        val record = runCatching {
            AudioRecord.Builder()
                .setAudioFormat(format)
                .setBufferSizeInBytes(minBuf * 2)
                .setAudioPlaybackCaptureConfig(captureConfig)
                .build()
        }.getOrElse { err ->
            SndcpyHostRuntime.update {
                it.copy(error = err.message ?: "AudioPlaybackCapture failed", isClientConnected = false)
            }
            return
        }

        if (record.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { record.release() }
            SndcpyHostRuntime.update {
                it.copy(error = "AudioRecord failed to initialize", isClientConnected = false)
            }
            return
        }

        audioRecord = record
        val buf = ByteArray(1920) // ~10 ms at 48 kHz 16-bit stereo PCM
        var totalBytes = 0L
        try {
            record.startRecording()
            val out = BufferedOutputStream(client.outputStream, 8192)
            while (serverJob?.isActive == true && !client.isClosedCompat()) {
                val read = record.read(buf, 0, buf.size)
                if (read <= 0) {
                    if (read < 0) break
                    continue
                }
                val aligned = read - (read % 2)
                if (aligned <= 0) continue
                out.write(buf, 0, aligned)
                out.flush()
                totalBytes += aligned
                if (totalBytes % (1920L * 25L) < aligned) {
                    SndcpyHostRuntime.update { it.copy(bytesSent = totalBytes) }
                }
            }
        } catch (_: Exception) {
            // Client disconnected or socket closed
        } finally {
            runCatching {
                record.stop()
                record.release()
            }
            if (audioRecord === record) audioRecord = null
        }
    }

    private fun LocalSocket.isClosedCompat(): Boolean =
        runCatching { fileDescriptor == null }.getOrDefault(false)

    private fun stopStreamingResourcesOnly() {
        serverJob?.cancel()
        serverJob = null
        runCatching { activeClient?.close() }
        activeClient = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        runCatching {
            audioRecord?.stop()
            audioRecord?.release()
        }
        audioRecord = null
        val proj = mediaProjection
        val cb = projectionCallback
        mediaProjection = null
        projectionCallback = null
        if (proj != null) {
            if (cb != null) runCatching { proj.unregisterCallback(cb) }
            runCatching { proj.stop() }
        }
    }

    private fun stopServerAndSelf() {
        stopStreamingResourcesOnly()
        SndcpyHostRuntime.resetIdle()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        stopStreamingResourcesOnly()
        SndcpyHostRuntime.resetIdle()
        scope.cancel()
        super.onDestroy()
    }

    private fun buildNotification(): Notification {
        val stopPending = PendingIntent.getService(
            this,
            92,
            Intent(this, SndcpyHostService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
        val contentPending = if (launchIntent != null) {
            PendingIntent.getActivity(
                this,
                91,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        } else {
            null
        }
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        builder
            .setSmallIcon(R.drawable.ic_sndcpy_audio)
            .setContentTitle("DockLink Audio Server (sndcpy)")
            .setContentText("Sharing internal audio on localabstract:$SOCKET_NAME")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(
                Notification.Action.Builder(null, "Stop", stopPending).build()
            )
        if (contentPending != null) {
            builder.setContentIntent(contentPending)
        }
        return builder.build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "Embedded sndcpy Audio Server",
                    NotificationManager.IMPORTANCE_LOW
                )
            )
        }
    }

    companion object {
        const val SOCKET_NAME = "sndcpy"
        const val SAMPLE_RATE_HZ = 48_000
        const val ACTION_START = "com.example.core.scrcpy.ACTION_START_SNDCPY"
        const val ACTION_STOP = "com.example.core.scrcpy.ACTION_STOP_SNDCPY"
        private const val CHANNEL_ID = "docklink_embedded_sndcpy"
        private const val NOTIFICATION_ID = 4089
        private const val EXTRA_RESULT_CODE = "extra_result_code"
        private const val EXTRA_RESULT_DATA = "extra_result_data"

        fun start(context: Context, resultCode: Int, data: Intent) {
            val intent = Intent(context, SndcpyHostService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, data)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.startService(
                    Intent(context, SndcpyHostService::class.java).apply {
                        action = ACTION_STOP
                    }
                )
            }
        }
    }
}
