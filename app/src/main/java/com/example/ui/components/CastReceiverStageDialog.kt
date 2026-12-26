package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.net.Uri
import android.os.BatteryManager
import android.webkit.WebView
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.core.cast.CastMediaType
import com.example.core.cast.CastReceiverState
import com.example.core.cast.IncomingCastMedia
import com.example.ui.icons.automirrored.filled.OpenInNew
import com.example.ui.icons.filled.Cast
import com.example.ui.icons.filled.MusicNote
import com.example.ui.icons.filled.Pause
import com.example.ui.icons.filled.Stop
import com.example.ui.icons.filled.VolumeUp
import com.example.ui.theme.MonoTextStyle
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Full-screen Cast Receiver Stage overlay supporting:
 * - Standby TV / Monitor display with LAN Web Caster QR code & live protocol badges
 * - Native Video / Audio playback with Play/Pause, Seek, Volume, and Stop controls
 * - Full-screen AirPlay / Web Caster photo display
 * - Embedded WebView playback for DIAL / YouTube / web apps
 */
@Composable
fun CastReceiverStageDialog(
    state: CastReceiverState,
    onStartReceiver: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Float) -> Unit,
    onUpdatePlaybackTelemetry: (positionSeconds: Float, durationSeconds: Float) -> Unit,
    onSetVolume: (Float) -> Unit,
    onStopMedia: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current

    BackHandler {
        onClose()
    }

    Surface(
        color = Color(0xFF0A0D13),
        contentColor = Color(0xFFF2F6FF),
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("cast_receiver_stage_overlay")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF111722))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("cast_stage_close_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close Cast Receiver screen",
                        tint = Color(0xFFF2F6FF)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.activeMedia?.title ?: state.config.deviceName,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFFF2F6FF),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = state.activeMedia?.let {
                            "${it.protocol.displayName} · ${it.senderAddress ?: "LAN"}"
                        } ?: state.statusSummary,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF9EB0CC),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                state.activeMedia?.url?.let { activeUrl ->
                    IconButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(activeUrl))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        },
                        modifier = Modifier.testTag("cast_stage_open_external_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "Open stream externally",
                            tint = Color(0xFF9EB0CC)
                        )
                    }
                }
            }

            val media = state.activeMedia
            if (media == null) {
                CastStandbyStage(
                    state = state,
                    onStartReceiver = onStartReceiver,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            } else {
                CastActiveMediaStage(
                    media = media,
                    onTogglePlayPause = onTogglePlayPause,
                    onSeekTo = onSeekTo,
                    onUpdatePlaybackTelemetry = onUpdatePlaybackTelemetry,
                    onSetVolume = onSetVolume,
                    onStopMedia = onStopMedia,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            }
        }
    }
}

@Composable
private fun CastStandbyStage(
    state: CastReceiverState,
    onStartReceiver: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    Box(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.widthIn(max = 560.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
            LaunchedEffect(Unit) {
                while (true) {
                    nowMillis = System.currentTimeMillis()
                    delay(15_000L)
                }
            }
            val batteryPct = remember(context, nowMillis) {
                val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
                bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                    ?.takeIf { it in 0..100 }
            }
            val clockText = remember(nowMillis) {
                SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(nowMillis))
            }
            val dateText = remember(nowMillis) {
                SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(nowMillis))
            }

            // Ambient Desk Kiosk clock + telemetry bar
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF141C29),
                border = BorderStroke(1.dp, Color(0xFF28354A)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("cast_stage_ambient_clock_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = clockText,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFF2F6FF)
                        )
                        Text(
                            text = dateText,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF9EB0CC)
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        TelemetryPill(
                            label = if (state.lanIp.isNotBlank()) state.lanIp else "LAN Offline",
                            dotColor = if (state.running) Color(0xFF4ADE80) else Color(0xFF64748B),
                            containerColor = Color(0xFF1D283A)
                        )
                        if (batteryPct != null) {
                            Text(
                                text = "Battery $batteryPct%",
                                style = MonoTextStyle,
                                color = Color(0xFF9EB0CC),
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }
            }

            Icon(
                imageVector = Icons.Filled.Cast,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = state.config.deviceName,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFF2F6FF),
                textAlign = TextAlign.Center
            )
            Text(
                text = if (state.running) {
                    "Ready to receive AirPlay, Cast/DIAL, DLNA, or Web Caster streams on ${state.lanIp.ifBlank { "your Wi-Fi network" }}."
                } else {
                    "Receiver is currently stopped. Start it to advertise on your Wi-Fi network."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF9EB0CC),
                textAlign = TextAlign.Center
            )

            if (!state.running) {
                Button(
                    onClick = onStartReceiver,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("cast_stage_start_btn")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Start Cast Receiver")
                }
            }

            // Protocol badges
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.Center
            ) {
                state.protocolStatuses.forEach { st ->
                    val dot = if (st.active) Color(0xFF4ADE80) else Color(0xFF64748B)
                    Box(modifier = Modifier.padding(horizontal = 4.dp)) {
                        TelemetryPill(
                            label = if (st.active) "${st.protocol.displayName} :${st.boundPort}" else st.protocol.displayName,
                            dotColor = dot,
                            containerColor = Color(0xFF182130)
                        )
                    }
                }
            }

            // QR code for LAN Web Caster
            state.webCasterUrl?.let { webUrl ->
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFF141C29),
                    border = BorderStroke(1.dp, Color(0xFF28354A)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QrCodeCard(
                            payload = webUrl,
                            caption = "Scan from any phone or laptop on Wi-Fi to cast videos, YouTube, or photos",
                            qrSize = 168.dp
                        )
                        Text(
                            text = webUrl,
                            style = MonoTextStyle,
                            color = Color(0xFF7DD3FC),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Recent receiver log
            if (state.recentEvents.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF141C29),
                    border = BorderStroke(1.dp, Color(0xFF233044)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Recent Cast Activity",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF9EB0CC)
                        )
                        state.recentEvents.take(5).forEach { ev ->
                            Text(
                                text = "[${ev.protocol.shortBadge}] ${ev.message}",
                                style = MonoTextStyle,
                                color = Color(0xFFCBD5E1),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CastActiveMediaStage(
    media: IncomingCastMedia,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Float) -> Unit,
    onUpdatePlaybackTelemetry: (Float, Float) -> Unit,
    onSetVolume: (Float) -> Unit,
    onStopMedia: () -> Unit,
    modifier: Modifier = Modifier
) {
    var webViewStageRef by remember(media.id) { mutableStateOf<WebView?>(null) }

    LaunchedEffect(media.id, media.webControlNonce) {
        val wv = webViewStageRef ?: return@LaunchedEffect
        val cmd = media.webControlCommand ?: return@LaunchedEffect
        val js = when (cmd) {
            "play" -> "document.querySelectorAll('video,audio').forEach(function(e){try{e.play();}catch(_){}});"
            "pause" -> "document.querySelectorAll('video,audio').forEach(function(e){try{e.pause();}catch(_){}});"
            else -> "document.querySelectorAll('video,audio').forEach(function(e){try{if(e.paused)e.play();else e.pause();}catch(_){}});"
        }
        runCatching { wv.evaluateJavascript(js, null) }
    }

    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            when (media.type) {
                CastMediaType.PHOTO -> {
                    val bitmap = remember(media.id, media.photoBytes) {
                        media.photoBytes?.let { bytes ->
                            runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull()
                        }
                    }
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = media.title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else if (!media.url.isNullOrBlank()) {
                        ProxiedWebView(
                            initialUrl = media.url.orEmpty(),
                            proxyRule = null,
                            autoSyncUrl = true,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text("Unable to decode image", color = Color(0xFF9EB0CC))
                    }
                }

                CastMediaType.WEB_APP -> {
                    if (!media.url.isNullOrBlank()) {
                        ProxiedWebView(
                            initialUrl = media.url.orEmpty(),
                            proxyRule = null,
                            autoSyncUrl = true,
                            onWebViewReady = { webViewStageRef = it },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                CastMediaType.VIDEO,
                CastMediaType.AUDIO,
                CastMediaType.MIRROR_STREAM -> {
                    if (media.type == CastMediaType.AUDIO && media.url.isNullOrBlank()) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MusicNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(64.dp)
                            )
                            Text(
                                text = media.title,
                                style = MaterialTheme.typography.titleLarge,
                                color = Color(0xFFF2F6FF),
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = if (media.isPlaying) "Streaming AirPlay RAOP PCM Audio" else "Paused",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF9EB0CC)
                            )
                        }
                    } else {
                        CastNativeMediaPlayer(
                            media = media,
                            onUpdatePlaybackTelemetry = onUpdatePlaybackTelemetry,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }

        // Bottom Transport Bar
        Surface(
            color = Color(0xFF111722),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (media.type == CastMediaType.VIDEO || media.type == CastMediaType.AUDIO) {
                    val duration = media.durationSeconds.coerceAtLeast(1f)
                    var sliderDraft by remember(media.id) { mutableFloatStateOf(media.positionSeconds) }
                    LaunchedEffect(media.positionSeconds) {
                        sliderDraft = media.positionSeconds
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = formatCastTime(sliderDraft),
                            style = MonoTextStyle,
                            color = Color(0xFFCBD5E1)
                        )
                        Slider(
                            value = sliderDraft.coerceIn(0f, duration),
                            onValueChange = { sliderDraft = it },
                            onValueChangeFinished = { onSeekTo(sliderDraft) },
                            valueRange = 0f..duration,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = formatCastTime(media.durationSeconds),
                            style = MonoTextStyle,
                            color = Color(0xFFCBD5E1)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (media.type == CastMediaType.VIDEO || media.type == CastMediaType.AUDIO || media.type == CastMediaType.WEB_APP) {
                        Button(
                            onClick = onTogglePlayPause,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("cast_stage_play_pause_btn")
                        ) {
                            Icon(
                                imageVector = if (media.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (media.isPlaying) "Pause" else "Play"
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (media.isPlaying) "Pause" else "Play")
                        }
                        if (media.type == CastMediaType.VIDEO || media.type == CastMediaType.AUDIO) {
                            Icon(
                                imageVector = Icons.Filled.VolumeUp,
                                contentDescription = "Volume",
                                tint = Color(0xFF9EB0CC),
                                modifier = Modifier.size(18.dp)
                            )
                            Slider(
                                value = media.volume,
                                onValueChange = onSetVolume,
                                valueRange = 0f..1f,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                    } else {
                        Spacer(Modifier.weight(1f))
                    }

                    OutlinedButton(
                        onClick = onStopMedia,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("cast_stage_stop_media_btn")
                    ) {
                        Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Stop")
                    }
                }
            }
        }
    }
}

@Composable
private fun CastNativeMediaPlayer(
    media: IncomingCastMedia,
    onUpdatePlaybackTelemetry: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var videoViewRef by remember(media.id) { mutableStateOf<VideoView?>(null) }
    var mediaPlayerRef by remember(media.id) { mutableStateOf<MediaPlayer?>(null) }
    var playbackError by remember(media.id) { mutableStateOf<String?>(null) }

    LaunchedEffect(media.id, media.isPlaying) {
        val vv = videoViewRef ?: return@LaunchedEffect
        runCatching {
            if (media.isPlaying && !vv.isPlaying) vv.start()
            else if (!media.isPlaying && vv.isPlaying) vv.pause()
        }
    }

    LaunchedEffect(media.id, media.volume) {
        runCatching {
            mediaPlayerRef?.setVolume(media.volume, media.volume)
        }
    }

    LaunchedEffect(media.id, media.positionSeconds) {
        val vv = videoViewRef ?: return@LaunchedEffect
        val targetMs = (media.positionSeconds * 1000f).toInt()
        if (kotlin.math.abs(vv.currentPosition - targetMs) > 2500) {
            runCatching { vv.seekTo(targetMs) }
        }
    }

    LaunchedEffect(media.id) {
        while (true) {
            delay(1000L)
            val vv = videoViewRef
            if (vv != null && vv.duration > 0) {
                onUpdatePlaybackTelemetry(
                    vv.currentPosition / 1000f,
                    vv.duration / 1000f
                )
            }
        }
    }

    DisposableEffect(media.id) {
        onDispose {
            runCatching { videoViewRef?.stopPlayback() }
            videoViewRef = null
            mediaPlayerRef = null
        }
    }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        AndroidView(
            factory = { ctx ->
                VideoView(ctx).apply {
                    setOnPreparedListener { mp ->
                        mediaPlayerRef = mp
                        mp.setVolume(media.volume, media.volume)
                        if (media.durationSeconds <= 0f && mp.duration > 0) {
                            onUpdatePlaybackTelemetry(0f, mp.duration / 1000f)
                        }
                        if (media.isPlaying) start()
                    }
                    setOnErrorListener { _, what, extra ->
                        playbackError = "Playback error ($what/$extra) — tap Open Externally above for VLC/MX."
                        true
                    }
                    media.url?.let { rawUrl ->
                        val headers = media.referer?.takeIf { it.isNotBlank() }?.let { mapOf("Referer" to it) }
                        if (headers != null) {
                            setVideoURI(Uri.parse(rawUrl), headers)
                        } else {
                            setVideoURI(Uri.parse(rawUrl))
                        }
                    }
                    videoViewRef = this
                }
            },
            update = { vv -> videoViewRef = vv },
            modifier = Modifier.fillMaxSize()
        )

        if (media.type == CastMediaType.AUDIO) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(24.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.MusicNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(64.dp)
                )
                Text(
                    text = media.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = Color(0xFFF2F6FF),
                    textAlign = TextAlign.Center
                )
            }
        }

        playbackError?.let { err ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xCC1E293B),
                modifier = Modifier.padding(20.dp)
            ) {
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFFCA5A5),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }
    }
}

private fun formatCastTime(seconds: Float): String {
    val total = seconds.toInt().coerceAtLeast(0)
    val mins = total / 60
    val secs = total % 60
    return "%02d:%02d".format(mins, secs)
}
