package com.example.ui.components.link

import android.graphics.BitmapFactory
import android.os.SystemClock
import android.util.LruCache
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import com.example.ui.icons.filled.Alarm
import com.example.ui.icons.filled.Apps
import com.example.ui.icons.filled.BluetoothAudio
import androidx.compose.material.icons.filled.Call
import com.example.ui.icons.filled.DoNotDisturbOn
import com.example.ui.icons.filled.GraphicEq
import com.example.ui.icons.filled.Headphones
import com.example.ui.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import com.example.ui.icons.filled.NotificationsActive
import com.example.ui.icons.filled.NotificationsOff
import com.example.ui.icons.filled.Pause
import com.example.ui.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.PlayArrow
import com.example.ui.icons.filled.PushPin
import com.example.ui.icons.filled.Repeat
import com.example.ui.icons.filled.RepeatOne
import com.example.ui.icons.filled.RingVolume
import com.example.ui.icons.filled.Shuffle
import com.example.ui.icons.filled.SkipNext
import com.example.ui.icons.filled.SkipPrevious
import com.example.ui.icons.filled.Speaker
import com.example.ui.icons.filled.SpeakerGroup
import com.example.ui.icons.filled.Stop
import com.example.ui.icons.filled.Timer
import com.example.ui.icons.filled.Usb
import com.example.ui.icons.filled.Vibration
import com.example.ui.icons.filled.VolumeOff
import com.example.ui.icons.filled.VolumeUp
import com.example.ui.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import com.example.core.link.AppAudioState
import com.example.core.link.AudioOutputRoute
import com.example.core.link.DndMode
import com.example.core.link.MediaSessionInfo
import com.example.core.link.RemoteSndcpyAudioReceiver
import com.example.core.link.RemoteSndcpyAudioState
import com.example.core.link.RingerMode
import com.example.core.link.SoundMediaState
import com.example.core.link.VolumeStreamType
import com.example.core.network.DockHttpClients
import com.example.ui.components.MachinedCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.MonoTextStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.Request
import kotlin.math.roundToInt

private val artworkBitmapCache = LruCache<String, ImageBitmap>(12)

@Composable
private fun rememberRemoteArtworkBitmap(uri: String?): ImageBitmap? {
    var bitmap by remember(uri) { mutableStateOf(uri?.let { artworkBitmapCache.get(it) }) }
    LaunchedEffect(uri) {
        if (uri.isNullOrBlank() || (!uri.startsWith("http://", true) && !uri.startsWith("https://", true))) {
            bitmap = null
            return@LaunchedEffect
        }
        artworkBitmapCache.get(uri)?.let { cached ->
            bitmap = cached
            return@LaunchedEffect
        }
        bitmap = withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder().url(uri).build()
                DockHttpClients.shared.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val bytes = resp.body?.bytes() ?: return@use null
                    if (bytes.isEmpty() || bytes.size > 2 * 1024 * 1024) return@use null
                    val targetPx = 220
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                    var sample = 1
                    val largest = maxOf(bounds.outWidth, bounds.outHeight)
                    while (largest / (sample * 2) >= targetPx && sample < 16) {
                        sample *= 2
                    }
                    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)?.asImageBitmap()?.also {
                        artworkBitmapCache.put(uri, it)
                    }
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
    pinnedMediaApps: List<Pair<String, String>> = emptyList(),
    onTogglePinMediaApp: (String, String) -> Unit = { _, _ -> },
    onStartSleepTimer: (Int) -> Unit = {},
    onCancelSleepTimer: () -> Unit = {},
    isPrivilegedShellActive: Boolean = false,
    onSetAppVolume: (String, Int) -> Unit = { _, _ -> },
    onToggleAppMute: (String, Boolean) -> Unit = { _, _ -> },
    onSelectAudioOutput: (AudioOutputRoute) -> Unit,
    onOpenAudioOutputSwitcher: () -> Unit,
    onToggleFindDevice: () -> Unit,
    isControllingLocalDevice: Boolean = false,
    targetDeviceName: String = "",
    remoteSndcpyAudioState: RemoteSndcpyAudioState = RemoteSndcpyAudioState(),
    onStartConnectedDeviceSound: () -> Unit = {},
    onStopConnectedDeviceSound: () -> Unit = {},
    onSetRemoteSndcpyMuted: (Boolean) -> Unit = {},
    onSetRemoteSndcpyGain: (Int) -> Unit = {},
    onSetRemoteSndcpyDelay: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Five-Channel Volume Mixer (top of Sound & Media)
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

        // 2. Per-App Volume (active when Shizuku or ADB shell is available)
        PerAppVolumeCard(
            appVolumes = state.appVolumes,
            isShellActive = isPrivilegedShellActive || state.perAppVolumeSupported,
            onSetAppVolume = onSetAppVolume,
            onToggleAppMute = onToggleAppMute
        )

        // 2b. Media Sleep Timer
        MediaSleepTimerCard(
            endEpochMs = state.sleepTimerEndEpochMs,
            onStartTimer = onStartSleepTimer,
            onCancelTimer = onCancelSleepTimer
        )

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
            Spacer(Modifier.height(4.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                RingerMode.entries.forEach { mode ->
                    val icon = when (mode) {
                        RingerMode.SILENT -> Icons.Filled.NotificationsOff
                        RingerMode.VIBRATE -> Icons.Filled.Vibration
                        RingerMode.NORMAL -> Icons.Filled.NotificationsActive
                    }
                    FilterChip(
                        selected = state.ringerMode == mode,
                        onClick = { onSetRingerMode(mode) },
                        leadingIcon = {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = mode.label,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("link_ringer_${mode.name.lowercase()}")
                    )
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
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("link_dnd_${dnd.name.lowercase()}")
                    )
                }
            }
        }

        // 4. Audio Output Selection (with integrated auto-sndcpy "This Device (Wi-Fi Sound)")
        val sndcpySelected = remoteSndcpyAudioState.isActive || remoteSndcpyAudioState.isStarting
        val activeOutputLabel = when {
            remoteSndcpyAudioState.isActive -> stringResource(R.string.link_audio_this_device_chip)
            remoteSndcpyAudioState.isStarting -> stringResource(R.string.link_audio_this_device_starting)
            else -> state.audioOutputs.firstOrNull { it.isActive }?.label
        }
        val displayTargetName = targetDeviceName.ifBlank {
            remoteSndcpyAudioState.targetLabel.ifBlank { stringResource(R.string.link_audio_connected_device_fallback) }
        }
        val animatedSndcpyLevel by animateFloatAsState(
            targetValue = remoteSndcpyAudioState.levelFraction.coerceIn(0f, 1f),
            animationSpec = tween(durationMillis = 120),
            label = "remoteSndcpyLevel"
        )
        CollapsibleLinkCard(
            title = stringResource(R.string.link_audio_output),
            icon = Icons.Filled.SpeakerGroup,
            testTag = "link_card_audio_output",
            initiallyExpanded = true,
            collapsedSummary = activeOutputLabel,
            borderColor = if (remoteSndcpyAudioState.isActive) {
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
            trailing = {
                FilledTonalButton(
                    onClick = onOpenAudioOutputSwitcher,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("link_open_audio_switcher")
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
            if (state.audioOutputs.isEmpty() && isControllingLocalDevice) {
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
                    if (!isControllingLocalDevice) {
                        FilterChip(
                            selected = sndcpySelected,
                            onClick = {
                                if (sndcpySelected) {
                                    onStopConnectedDeviceSound()
                                } else {
                                    onStartConnectedDeviceSound()
                                }
                            },
                            label = {
                                Text(
                                    text = stringResource(R.string.link_audio_this_device_chip),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(Icons.Filled.Wifi, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("link_audio_route_this_device_sndcpy")
                        )
                    }
                    state.audioOutputs.forEach { route ->
                        val icon = when (route.type) {
                            "BLUETOOTH" -> Icons.Filled.BluetoothAudio
                            "WIRED" -> Icons.Filled.Headphones
                            "USB" -> Icons.Filled.Usb
                            else -> Icons.Filled.Speaker
                        }
                        FilterChip(
                            selected = route.isActive && !sndcpySelected,
                            onClick = { onSelectAudioOutput(route) },
                            label = { Text(route.label, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                            leadingIcon = {
                                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("link_audio_route_${route.id}")
                        )
                    }
                }

                if (state.audioOutputs.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Route chips switch call/system audio. Use the switcher button for Media Output.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (!isControllingLocalDevice && !sndcpySelected && remoteSndcpyAudioState.error.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.link_audio_this_device_hint, displayTargetName),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                AnimatedVisibility(
                    visible = !isControllingLocalDevice && (sndcpySelected || !remoteSndcpyAudioState.error.isNullOrBlank())
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(
                            1.dp,
                            when {
                                !remoteSndcpyAudioState.error.isNullOrBlank() -> MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                                remoteSndcpyAudioState.isActive -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)
                                else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                            .testTag("link_audio_sndcpy_live_panel")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (remoteSndcpyAudioState.isStarting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.Speaker,
                                        contentDescription = null,
                                        tint = if (!remoteSndcpyAudioState.error.isNullOrBlank()) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.secondary
                                        },
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.link_audio_direction_fmt, displayTargetName),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag("link_audio_sndcpy_direction")
                                    )
                                    val sub = when {
                                        !remoteSndcpyAudioState.error.isNullOrBlank() -> remoteSndcpyAudioState.error.orEmpty()
                                        remoteSndcpyAudioState.statusDetail.isNotBlank() -> remoteSndcpyAudioState.statusDetail
                                        else -> stringResource(R.string.link_audio_this_device_starting)
                                    }
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (!remoteSndcpyAudioState.error.isNullOrBlank()) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag("link_audio_sndcpy_status")
                                    )
                                }
                                if (sndcpySelected) {
                                    OutlinedButton(
                                        onClick = onStopConnectedDeviceSound,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("link_audio_sndcpy_stop_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Stop,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = stringResource(R.string.action_stop),
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }

                            if (remoteSndcpyAudioState.isStarting) {
                                val detailLower = remoteSndcpyAudioState.statusDetail.lowercase()
                                val sndcpyStepIdx = when {
                                    detailLower.contains("connect") || detailLower.contains("audio") || detailLower.contains("stream") -> 3
                                    detailLower.contains("launch") || detailLower.contains("capture") || detailLower.contains("permission") -> 2
                                    detailLower.contains("sndcpy") || detailLower.contains("install") || detailLower.contains("download") -> 1
                                    else -> 0
                                }
                                com.example.ui.components.common.DockStepProgressBar(
                                    steps = listOf(
                                        stringResource(R.string.progress_step_adb),
                                        "sndcpy",
                                        stringResource(R.string.progress_step_capture),
                                        stringResource(R.string.progress_step_audio)
                                    ),
                                    activeStepIndex = sndcpyStepIdx,
                                    compact = true
                                )
                            }

                            if (remoteSndcpyAudioState.isActive) {
                                val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                                val lowColor = MaterialTheme.colorScheme.primary
                                val midColor = MaterialTheme.colorScheme.secondary
                                val peakColor = MaterialTheme.colorScheme.error
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .testTag("link_audio_sndcpy_meter")
                                ) {
                                    val r = CornerRadius(size.height / 2f, size.height / 2f)
                                    drawRoundRect(color = trackColor, cornerRadius = r)
                                    val fillW = (size.width * animatedSndcpyLevel).coerceIn(0f, size.width)
                                    if (fillW > 2f) {
                                        val barColor = when {
                                            animatedSndcpyLevel > 0.85f -> peakColor
                                            animatedSndcpyLevel > 0.6f -> midColor
                                            else -> lowColor
                                        }
                                        drawRoundRect(
                                            color = barColor,
                                            topLeft = Offset.Zero,
                                            size = Size(fillW, size.height),
                                            cornerRadius = r
                                        )
                                    }
                                }

                                val hostModeLabel = if (remoteSndcpyAudioState.usingEmbeddedHost) "DockLink" else "sndcpy"
                                Text(
                                    text = "${remoteSndcpyAudioState.kbps} kbps · 48 kHz PCM · $hostModeLabel · ${remoteSndcpyAudioState.delayMs} ms",
                                    style = MonoTextStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    IconButton(
                                        onClick = { onSetRemoteSndcpyMuted(!remoteSndcpyAudioState.isMuted) },
                                        modifier = Modifier.testTag("link_audio_sndcpy_mute_btn")
                                    ) {
                                        Icon(
                                            imageVector = if (remoteSndcpyAudioState.isMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                                            contentDescription = stringResource(R.string.wifi_audio_mute),
                                            tint = if (remoteSndcpyAudioState.isMuted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Slider(
                                        value = remoteSndcpyAudioState.gainPct.toFloat(),
                                        onValueChange = { onSetRemoteSndcpyGain(it.roundToInt()) },
                                        valueRange = 0f..200f,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("link_audio_sndcpy_gain_slider")
                                    )
                                    Text(
                                        text = "${remoteSndcpyAudioState.gainPct}%",
                                        style = MonoTextStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    RemoteSndcpyAudioReceiver.DELAY_PRESETS_MS.forEach { presetMs ->
                                        FilterChip(
                                            selected = remoteSndcpyAudioState.delayMs == presetMs,
                                            onClick = { onSetRemoteSndcpyDelay(presetMs) },
                                            label = {
                                                Text(
                                                    text = stringResource(R.string.audio_delay_ms_fmt, presetMs),
                                                    style = MonoTextStyle,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("link_audio_sndcpy_delay_$presetMs")
                                        )
                                    }
                                }
                            }
                        }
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
internal fun NowPlayingCard(
    media: MediaSessionInfo,
    availableMediaApps: List<Pair<String, String>>,
    pinnedMediaApps: List<Pair<String, String>> = emptyList(),
    onMediaAction: (String) -> Unit,
    onSeekMedia: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSelectMediaApp: (String) -> Unit,
    onTogglePinMediaApp: (String, String) -> Unit = { _, _ -> },
    showQuantizedSeekHint: Boolean = false
) {
    val artworkBitmap = rememberRemoteArtworkBitmap(media.artworkUri)
    var livePositionMs by remember(media.positionMs, media.capturedAtElapsedMs, media.isPlaying) {
        mutableLongStateOf(media.positionMs)
    }
    var isDraggingSeek by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(media.positionMs, media.capturedAtElapsedMs, media.isPlaying, media.durationMs) {
        if (!media.isPlaying || media.capturedAtElapsedMs <= 0L) {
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

    val canSeek = media.durationMs > 0L
    val effectiveDuration = if (canSeek) media.durationMs else 180_000L
    val currentFraction = when {
        !canSeek -> 0f
        isDraggingSeek -> dragFraction
        else -> (livePositionMs.toFloat() / effectiveDuration.toFloat()).coerceIn(0f, 1f)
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
            enabled = canSeek,
            onValueChange = {
                if (canSeek) {
                    isDraggingSeek = true
                    dragFraction = it
                }
            },
            onValueChangeFinished = {
                isDraggingSeek = false
                if (canSeek) {
                    val targetMs = (dragFraction * effectiveDuration).toLong()
                    onSeekMedia(targetMs)
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("link_media_seek_bar")
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val shownPos = if (isDraggingSeek && canSeek) (dragFraction * effectiveDuration).toLong() else livePositionMs
            Text(
                text = if (canSeek || livePositionMs > 0L) formatPlaybackTime(shownPos) else "--:--",
                style = MonoTextStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (canSeek && showQuantizedSeekHint) {
                Text(
                    text = "±10s steps via ADB",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                )
            }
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

        // Pinned Favorite Media Apps + Available Media App Selector
        val pinnedPkgSet = remember(pinnedMediaApps) { pinnedMediaApps.map { it.first }.toSet() }
        val mergedMediaApps = remember(pinnedMediaApps, availableMediaApps) {
            val out = linkedMapOf<String, String>()
            pinnedMediaApps.forEach { (pkg, label) -> out[pkg] = label }
            availableMediaApps.forEach { (pkg, label) -> out.putIfAbsent(pkg, label) }
            out.entries.map { it.key to it.value }
        }
        var editingPins by remember { mutableStateOf(false) }

        if (mergedMediaApps.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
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
                FilterChip(
                    selected = editingPins,
                    onClick = { editingPins = !editingPins },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.PushPin,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                    },
                    label = {
                        Text(
                            text = if (editingPins) stringResource(R.string.link_pin_media_apps_done)
                            else stringResource(R.string.link_pin_media_apps),
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("link_media_pin_mode_chip")
                )
            }
            Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                mergedMediaApps.forEach { (pkg, label) ->
                    val isPinned = pkg in pinnedPkgSet
                    FilterChip(
                        selected = if (editingPins) isPinned else pkg == media.packageName,
                        onClick = {
                            if (editingPins) {
                                onTogglePinMediaApp(pkg, label)
                            } else {
                                onSelectMediaApp(pkg)
                            }
                        },
                        leadingIcon = if (isPinned) {
                            {
                                Icon(
                                    imageVector = Icons.Filled.PushPin,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        } else null,
                        label = { Text(label, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("link_media_app_$pkg")
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MediaSleepTimerCard(
    endEpochMs: Long,
    onStartTimer: (Int) -> Unit,
    onCancelTimer: () -> Unit
) {
    var remainingSec by remember(endEpochMs) {
        mutableLongStateOf(((endEpochMs - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L))
    }
    LaunchedEffect(endEpochMs) {
        if (endEpochMs <= 0L) {
            remainingSec = 0L
            return@LaunchedEffect
        }
        while (true) {
            val left = ((endEpochMs - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
            remainingSec = left
            if (left <= 0L) break
            delay(1_000L)
        }
    }
    val active = endEpochMs > 0L && remainingSec > 0L
    val countdownText = formatPlaybackTime(remainingSec * 1000L)
    val presets = listOf(15, 30, 45, 60, 90)

    CollapsibleLinkCard(
        title = stringResource(R.string.link_sleep_timer_title),
        icon = Icons.Filled.Timer,
        testTag = "link_card_sleep_timer",
        initiallyExpanded = true,
        collapsedSummary = if (active) "$countdownText left" else stringResource(R.string.link_sleep_timer_idle),
        trailing = if (active) {
            {
                Text(
                    text = countdownText,
                    style = MonoTextStyle,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        } else null
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            presets.forEach { mins ->
                FilterChip(
                    selected = false,
                    onClick = { onStartTimer(mins) },
                    label = { Text("${mins}m", maxLines = 1, softWrap = false) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("link_sleep_timer_${mins}m")
                )
            }
            if (active) {
                FilterChip(
                    selected = true,
                    onClick = onCancelTimer,
                    label = {
                        Text(
                            text = stringResource(R.string.link_sleep_timer_cancel),
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("link_sleep_timer_cancel")
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PerAppVolumeCard(
    appVolumes: List<AppAudioState>,
    isShellActive: Boolean,
    onSetAppVolume: (String, Int) -> Unit,
    onToggleAppMute: (String, Boolean) -> Unit
) {
    CollapsibleLinkCard(
        title = stringResource(R.string.link_app_volumes_title),
        icon = Icons.Filled.VolumeUp,
        testTag = "link_card_app_volumes",
        initiallyExpanded = isShellActive,
        collapsedSummary = when {
            !isShellActive -> "Needs Local ADB"
            appVolumes.isEmpty() -> "No active apps"
            else -> "${appVolumes.size} app${if (appVolumes.size == 1) "" else "s"}"
        }
    ) {
        if (!isShellActive) {
            Text(
                text = stringResource(R.string.link_app_volumes_shell_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else if (appVolumes.isEmpty()) {
            Text(
                text = stringResource(R.string.link_app_volumes_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                appVolumes.forEach { app ->
                    if (app.supportsFineVolume) {
                        var isDragging by remember(app.packageName) { mutableStateOf(false) }
                        var localVol by remember(app.packageName) {
                            mutableFloatStateOf(if (app.isMuted) 0f else app.volumePercent.toFloat())
                        }
                        LaunchedEffect(app.volumePercent, app.isMuted, isDragging) {
                            if (!isDragging) {
                                localVol = if (app.isMuted) 0f else app.volumePercent.toFloat()
                            }
                        }
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                IconButton(
                                    onClick = { onToggleAppMute(app.packageName, !app.isMuted) },
                                    modifier = Modifier.testTag("link_app_mute_${app.packageName}")
                                ) {
                                    Icon(
                                        imageVector = if (app.isMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                                        contentDescription = stringResource(R.string.cd_link_mute_app, app.label),
                                        tint = if (app.isMuted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = app.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (app.isPlaying) {
                                        Text(
                                            text = "Playing",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                                Text(
                                    text = "${localVol.roundToInt()}%",
                                    style = MonoTextStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            Slider(
                                value = localVol.coerceIn(0f, 100f),
                                onValueChange = {
                                    isDragging = true
                                    localVol = it
                                },
                                onValueChangeFinished = {
                                    isDragging = false
                                    onSetAppVolume(app.packageName, localVol.roundToInt())
                                },
                                valueRange = 0f..100f,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("link_app_vol_${app.packageName}")
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (app.isPlaying) "Playing · Mute toggle only" else "Mute toggle only",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (app.isPlaying) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                FilterChip(
                                    selected = !app.isMuted,
                                    onClick = { onToggleAppMute(app.packageName, false) },
                                    label = { Text("Unmuted (100%)", maxLines = 1, softWrap = false) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("link_app_unmute_${app.packageName}")
                                )
                                FilterChip(
                                    selected = app.isMuted,
                                    onClick = { onToggleAppMute(app.packageName, !app.isMuted) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.VolumeOff,
                                            contentDescription = stringResource(R.string.cd_link_mute_app, app.label),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = { Text("Muted", maxLines = 1, softWrap = false) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("link_app_mute_${app.packageName}")
                                )
                            }
                        }
                    }
                }
                Text(
                    text = if (appVolumes.any { !it.supportsFineVolume }) {
                        "Needs Shizuku / ADB on target for fine per-app gain; audioop mute chips shown."
                    } else {
                        stringResource(R.string.link_app_volumes_gain_note)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
    var isDragging by remember(streamType) { mutableStateOf(false) }
    var localValue by remember(streamType) { mutableFloatStateOf(current.toFloat()) }
    LaunchedEffect(current, max, isDragging) {
        if (!isDragging) {
            localValue = current.toFloat()
        }
    }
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
            onValueChange = {
                isDragging = true
                localValue = it
            },
            onValueChangeFinished = {
                isDragging = false
                onValueCommit(localValue.roundToInt())
            },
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
