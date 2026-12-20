package com.example.ui.components.link

import android.graphics.BitmapFactory
import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BluetoothAudio
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.RingVolume
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material.icons.filled.SpeakerGroup
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.link.AudioOutputRoute
import com.example.core.link.DndMode
import com.example.core.link.MediaSessionInfo
import com.example.core.link.RingerMode
import com.example.core.link.SoundMediaState
import com.example.core.link.VolumeStreamType
import com.example.ui.components.MachinedCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.MonoTextStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

private val artworkHttpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()
}

@Composable
private fun rememberRemoteArtworkBitmap(uri: String?): ImageBitmap? {
    var bitmap by remember(uri) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(uri) {
        if (uri.isNullOrBlank() || (!uri.startsWith("http://", true) && !uri.startsWith("https://", true))) {
            bitmap = null
            return@LaunchedEffect
        }
        bitmap = withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder().url(uri).build()
                artworkHttpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val bytes = resp.body?.bytes() ?: return@use null
                    if (bytes.isEmpty() || bytes.size > 2 * 1024 * 1024) return@use null
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                }
            }.getOrNull()
        }
    }
    return bitmap
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LinkSoundMediaSection(
    state: SoundMediaState,
    onSetVolume: (VolumeStreamType, Int) -> Unit,
    onSetRingerMode: (RingerMode) -> Unit,
    onSetDndMode: (DndMode) -> Unit,
    onMediaAction: (String) -> Unit,
    onSeekMedia: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSelectMediaApp: (String) -> Unit,
    onSelectAudioOutput: (AudioOutputRoute) -> Unit,
    onOpenAudioOutputSwitcher: () -> Unit,
    onToggleFindDevice: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Now Playing & Media Deck
        NowPlayingCard(
            media = state.activeMedia,
            availableMediaApps = state.availableMediaApps,
            onMediaAction = onMediaAction,
            onSeekMedia = onSeekMedia,
            onToggleShuffle = onToggleShuffle,
            onCycleRepeat = onCycleRepeat,
            onSelectMediaApp = onSelectMediaApp
        )

        // 2. Five-Channel Volume Mixer
        val volumeSummary = buildList {
            state.volumes[VolumeStreamType.MEDIA]?.let { v ->
                val pct = if (v.max > 0) (v.current * 100 / v.max) else 0
                add("Media $pct%")
            }
            state.volumes[VolumeStreamType.RING]?.let { v ->
                val pct = if (v.max > 0) (v.current * 100 / v.max) else 0
                add("Ring $pct%")
            }
        }.joinToString(" • ")
        CollapsibleLinkCard(
            title = stringResource(R.string.link_volume_mixer),
            icon = Icons.Filled.VolumeUp,
            testTag = "link_card_volume_mixer",
            initiallyExpanded = true,
            collapsedSummary = volumeSummary.ifBlank { null }
        ) {
            VolumeStreamType.entries.forEach { streamType ->
                val vol = state.volumes[streamType]
                if (vol != null) {
                    VolumeSliderRow(
                        streamType = streamType,
                        current = vol.current,
                        min = vol.min,
                        max = vol.max,
                        onValueCommit = { newVal -> onSetVolume(streamType, newVal) }
                    )
                }
            }
        }

        // 3. Ringer Modes & Do Not Disturb
        CollapsibleLinkCard(
            title = stringResource(R.string.link_ringer_and_dnd),
            icon = Icons.Filled.DoNotDisturbOn,
            testTag = "link_card_ringer_dnd",
            initiallyExpanded = true,
            collapsedSummary = "${state.ringerMode.label} • ${state.dndMode.label}"
        ) {
            Text(
                text = stringResource(R.string.link_ringer_mode_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    RingerMode.entries.forEach { mode ->
                        val selected = state.ringerMode == mode
                        val icon = when (mode) {
                            RingerMode.SILENT -> Icons.Filled.NotificationsOff
                            RingerMode.VIBRATE -> Icons.Filled.Vibration
                            RingerMode.NORMAL -> Icons.Filled.NotificationsActive
                        }
                        Surface(
                            onClick = { onSetRingerMode(mode) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) MaterialTheme.colorScheme.secondaryContainer
                            else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("link_ringer_${mode.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.link_dnd_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                DndMode.entries.forEach { dnd ->
                    FilterChip(
                        selected = state.dndMode == dnd,
                        onClick = { onSetDndMode(dnd) },
                        label = { Text(dnd.label, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.testTag("link_dnd_${dnd.name.lowercase()}")
                    )
                }
            }
        }

        // 4. Audio Output Selection
        val activeOutputLabel = state.audioOutputs.firstOrNull { it.isActive }?.label
        CollapsibleLinkCard(
            title = stringResource(R.string.link_audio_output),
            icon = Icons.Filled.SpeakerGroup,
            testTag = "link_card_audio_output",
            initiallyExpanded = true,
            collapsedSummary = activeOutputLabel,
            trailing = {
                FilledTonalButton(
                    onClick = onOpenAudioOutputSwitcher,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("link_open_audio_switcher")
                ) {
                    Text(
                        text = stringResource(R.string.link_audio_switcher_btn),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        ) {
            if (state.audioOutputs.isEmpty()) {
                Text(
                    text = stringResource(R.string.link_audio_output_unavailable),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    state.audioOutputs.forEach { route ->
                        val icon = when (route.type) {
                            "BLUETOOTH" -> Icons.Filled.BluetoothAudio
                            "WIRED" -> Icons.Filled.Headphones
                            "USB" -> Icons.Filled.Usb
                            else -> Icons.Filled.Speaker
                        }
                        FilterChip(
                            selected = route.isActive,
                            onClick = { onSelectAudioOutput(route) },
                            label = { Text(route.label, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                            leadingIcon = {
                                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            modifier = Modifier.testTag("link_audio_route_${route.id}")
                        )
                    }
                }
            }
        }

        // 5. Find Device (Audible Ringing)
        FindDeviceCard(
            isRinging = state.isFindingDevice,
            onToggleFindDevice = onToggleFindDevice
        )
    }
}

@Composable
private fun NowPlayingCard(
    media: MediaSessionInfo,
    availableMediaApps: List<Pair<String, String>>,
    onMediaAction: (String) -> Unit,
    onSeekMedia: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSelectMediaApp: (String) -> Unit
) {
    val artworkBitmap = rememberRemoteArtworkBitmap(media.artworkUri)
    var livePositionMs by remember(media.positionMs, media.capturedAtElapsedMs, media.isPlaying) {
        mutableLongStateOf(media.positionMs)
    }
    var isDraggingSeek by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(media.positionMs, media.capturedAtElapsedMs, media.isPlaying, media.durationMs) {
        if (!media.isPlaying) {
            livePositionMs = media.positionMs
            return@LaunchedEffect
        }
        while (true) {
            val elapsed = (SystemClock.elapsedRealtime() - media.capturedAtElapsedMs).coerceAtLeast(0L)
            val est = media.positionMs + (elapsed * media.playbackSpeed.coerceAtLeast(0.5f)).toLong()
            livePositionMs = if (media.durationMs > 0L) est.coerceAtMost(media.durationMs) else est
            delay(1_000L)
        }
    }

    val effectiveDuration = media.durationMs.coerceAtLeast(
        if (livePositionMs > 0L) (livePositionMs + 60_000L) else 180_000L
    )
    val currentFraction = if (isDraggingSeek) {
        dragFraction
    } else {
        (livePositionMs.toFloat() / effectiveDuration.toFloat()).coerceIn(0f, 1f)
    }

    CollapsibleLinkCard(
        title = stringResource(R.string.link_now_playing),
        icon = Icons.Filled.GraphicEq,
        testTag = "link_card_now_playing",
        initiallyExpanded = true,
        collapsedSummary = media.title.ifBlank { stringResource(R.string.link_no_active_media) },
        borderColor = if (media.isPlaying) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
        else MaterialTheme.colorScheme.outlineVariant,
        trailing = {
            if (media.appLabel.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.widthIn(max = 120.dp)
                ) {
                    Text(
                        text = media.appLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }
    ) {

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Artwork Tile
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (artworkBitmap != null) {
                    Image(
                        bitmap = artworkBitmap,
                        contentDescription = stringResource(R.string.cd_link_media_artwork),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.MusicNote,
                        contentDescription = stringResource(R.string.cd_link_media_artwork),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = media.title.ifBlank { stringResource(R.string.link_no_active_media) },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitle = listOf(media.artist, media.album)
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                    .ifBlank {
                        if (media.hasActiveTrack) media.packageName
                        else stringResource(R.string.link_media_idle_hint)
                    }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (media.isPlaying) stringResource(R.string.link_media_playing)
                    else stringResource(R.string.link_media_paused),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (media.isPlaying) MaterialTheme.colorScheme.secondary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Seek bar & playback position
        Slider(
            value = currentFraction,
            onValueChange = {
                isDraggingSeek = true
                dragFraction = it
            },
            onValueChangeFinished = {
                isDraggingSeek = false
                val targetMs = (dragFraction * effectiveDuration).toLong()
                onSeekMedia(targetMs)
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("link_media_seek_bar")
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val shownPos = if (isDraggingSeek) (dragFraction * effectiveDuration).toLong() else livePositionMs
            Text(
                text = formatPlaybackTime(shownPos),
                style = MonoTextStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = if (media.durationMs > 0L) formatPlaybackTime(media.durationMs) else "--:--",
                style = MonoTextStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(6.dp))

        // Transport Controls: Shuffle | Prev | Play/Pause | Next | Repeat
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onToggleShuffle,
                modifier = Modifier.testTag("link_media_shuffle")
            ) {
                Icon(
                    imageVector = Icons.Filled.Shuffle,
                    contentDescription = stringResource(R.string.cd_link_media_shuffle),
                    tint = if (media.shuffleEnabled) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(
                onClick = { onMediaAction("previous") },
                modifier = Modifier.testTag("link_media_prev")
            ) {
                Icon(
                    imageVector = Icons.Filled.SkipPrevious,
                    contentDescription = stringResource(R.string.cd_link_media_prev),
                    modifier = Modifier.size(28.dp)
                )
            }

            FilledIconButton(
                onClick = { onMediaAction("play_pause") },
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .size(54.dp)
                    .testTag("link_media_play_pause")
            ) {
                Icon(
                    imageVector = if (media.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = stringResource(R.string.cd_link_media_play_pause),
                    modifier = Modifier.size(30.dp)
                )
            }

            IconButton(
                onClick = { onMediaAction("next") },
                modifier = Modifier.testTag("link_media_next")
            ) {
                Icon(
                    imageVector = Icons.Filled.SkipNext,
                    contentDescription = stringResource(R.string.cd_link_media_next),
                    modifier = Modifier.size(28.dp)
                )
            }

            IconButton(
                onClick = onCycleRepeat,
                modifier = Modifier.testTag("link_media_repeat")
            ) {
                Icon(
                    imageVector = if (media.repeatMode == 1) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                    contentDescription = stringResource(R.string.cd_link_media_repeat),
                    tint = if (media.repeatMode > 0) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Media Application Selector
        if (availableMediaApps.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    imageVector = Icons.Filled.Apps,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(R.string.link_media_app_select),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                availableMediaApps.forEach { (pkg, label) ->
                    FilterChip(
                        selected = pkg == media.packageName,
                        onClick = { onSelectMediaApp(pkg) },
                        label = { Text(label, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.testTag("link_media_app_$pkg")
                    )
                }
            }
        }
    }
}

@Composable
private fun VolumeSliderRow(
    streamType: VolumeStreamType,
    current: Int,
    min: Int,
    max: Int,
    onValueCommit: (Int) -> Unit
) {
    var localValue by remember(current, max) { mutableFloatStateOf(current.toFloat()) }
    val icon: ImageVector = when (streamType) {
        VolumeStreamType.MEDIA -> Icons.Filled.MusicNote
        VolumeStreamType.RING -> Icons.Filled.RingVolume
        VolumeStreamType.NOTIFICATION -> Icons.Filled.Notifications
        VolumeStreamType.ALARM -> Icons.Filled.Alarm
        VolumeStreamType.CALL -> Icons.Filled.Call
    }

    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = streamType.label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "${localValue.roundToInt()} / $max",
                style = MonoTextStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
        }
        Slider(
            value = localValue.coerceIn(min.toFloat(), max.coerceAtLeast(1).toFloat()),
            onValueChange = { localValue = it },
            onValueChangeFinished = { onValueCommit(localValue.roundToInt()) },
            valueRange = min.toFloat()..max.coerceAtLeast(1).toFloat(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("link_vol_${streamType.name.lowercase()}")
        )
    }
}

@Composable
private fun FindDeviceCard(
    isRinging: Boolean,
    onToggleFindDevice: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "findPulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isRinging) 1.04f else 1f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "findPulseScale"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isRinging) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant,
        label = "findBorder"
    )

    CollapsibleLinkCard(
        title = stringResource(R.string.link_find_device_title),
        icon = Icons.Filled.PhoneInTalk,
        testTag = "link_card_find_device",
        initiallyExpanded = true,
        collapsedSummary = if (isRinging) stringResource(R.string.link_find_device_ringing) else "Tap to ring device",
        borderColor = borderColor
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (isRinging) MaterialTheme.colorScheme.errorContainer
                    else MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .size(44.dp)
                        .graphicsLayer {
                            scaleX = pulseScale
                            scaleY = pulseScale
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.PhoneInTalk,
                            contentDescription = null,
                            tint = if (isRinging) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Text(
                    text = if (isRinging) stringResource(R.string.link_find_device_ringing)
                    else stringResource(R.string.link_find_device_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(10.dp))
            Button(
                onClick = onToggleFindDevice,
                colors = if (isRinging) ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ) else ButtonDefaults.buttonColors(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("link_find_device_btn")
            ) {
                Icon(
                    imageVector = if (isRinging) Icons.Filled.Stop else Icons.Filled.NotificationsActive,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (isRinging) stringResource(R.string.link_stop_ringing)
                    else stringResource(R.string.link_ring_device),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

private fun formatPlaybackTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%d:%02d".format(mins, secs)
}
