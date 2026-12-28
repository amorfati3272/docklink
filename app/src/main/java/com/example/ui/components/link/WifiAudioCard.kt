package com.example.ui.components.link

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.link.WifiAudioCodec
import com.example.core.link.WifiAudioConfig
import com.example.core.link.WifiAudioPacketCodec
import com.example.core.link.WifiAudioRole
import com.example.core.link.WifiAudioSource
import com.example.core.link.WifiAudioState
import com.example.ui.SndcpyRemoteStatus
import com.example.ui.components.DockCompactPrimaryButton
import com.example.ui.icons.automirrored.filled.OpenInNew
import com.example.ui.icons.filled.ContentCopy
import com.example.ui.icons.filled.Download
import com.example.ui.icons.filled.GraphicEq
import com.example.ui.icons.filled.Mic
import com.example.ui.icons.filled.MusicNote
import com.example.ui.icons.filled.Speaker
import com.example.ui.icons.filled.Stop
import com.example.ui.icons.filled.Tv
import com.example.ui.icons.filled.VolumeOff
import com.example.ui.icons.filled.VolumeUp
import com.example.ui.theme.MonoTextStyle
import kotlin.math.roundToInt

/**
 * Android-to-Android Wi-Fi Audio streamer & receiver card for Link (both standalone and inside
 * Sound & Media). Lets one Android phone act as a low-latency wireless speaker while another
 * streams System Audio (Android 10+) or Microphone (Android 7+) over Wi-Fi / LAN / Tailnet UDP.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WifiAudioCard(
    state: WifiAudioState,
    suggestedPeerIp: String = "",
    initiallyExpanded: Boolean = true,
    onStartReceiver: (WifiAudioConfig) -> Unit,
    onStartSender: (WifiAudioConfig) -> Unit,
    onStop: () -> Unit,
    onSetMuted: (Boolean) -> Unit,
    onSetGainPct: (Int) -> Unit,
    onSetDelayMs: (Int) -> Unit = {},
    onRefreshIp: () -> Unit = {},
    isAdbConnected: Boolean = false,
    sndcpyRemoteStatus: SndcpyRemoteStatus = SndcpyRemoteStatus(),
    onRefreshSndcpyStatus: () -> Unit = {},
    onDownloadAndInstallSndcpy: () -> Unit = {},
    onOpenSndcpyGitHub: () -> Unit = {},
    onPickSndcpyApk: () -> Unit = {},
    onToggleSndcpyHiddenOnTv: (Boolean) -> Unit = {},
    onToggleSndcpyAutoHide: (Boolean) -> Unit = {},
    onUninstallSndcpyFromTv: () -> Unit = {},
    showSndcpySection: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val copyToClipboard: (String) -> Unit = { text ->
        context.getSystemService(ClipboardManager::class.java)
            ?.setPrimaryClip(ClipData.newPlainText("DockLink", text))
    }
    var roleId by rememberSaveable { mutableStateOf(state.role.id) }
    var sourceId by rememberSaveable {
        mutableStateOf(
            if (state.supportsSystemAudioCapture) state.source.id else WifiAudioSource.MICROPHONE.id
        )
    }
    var targetHostDraft by rememberSaveable {
        mutableStateOf(state.targetHost.ifBlank { suggestedPeerIp })
    }
    var lastAutoFilledPeerIp by rememberSaveable {
        mutableStateOf(if (state.targetHost.isBlank()) suggestedPeerIp.trim() else "")
    }
    LaunchedEffect(suggestedPeerIp) {
        val next = suggestedPeerIp.trim()
        if (next.isNotBlank() && !state.isActive && !state.isStarting) {
            if (targetHostDraft.isBlank() || targetHostDraft.trim() == lastAutoFilledPeerIp) {
                targetHostDraft = next
                lastAutoFilledPeerIp = next
            }
        }
    }
    var portDraft by rememberSaveable { mutableStateOf(state.port.toString()) }
    var sampleRateHz by rememberSaveable { mutableIntStateOf(state.sampleRateHz) }
    var stereo by rememberSaveable { mutableStateOf(state.stereo) }
    var lowLatency by rememberSaveable { mutableStateOf(state.lowLatency) }
    var codecId by rememberSaveable { mutableStateOf(state.codec.id) }
    var delayMs by rememberSaveable { mutableIntStateOf(state.delayMs) }
    val selectedCodec = if (state.isActive || state.isStarting) {
        state.codec
    } else {
        WifiAudioCodec.entries.firstOrNull { it.id == codecId } ?: WifiAudioCodec.PCM
    }
    val activeDelayMs = if (state.isActive || state.isStarting) state.delayMs else delayMs

    val selectedRole = if (state.isActive || state.isStarting) {
        state.role
    } else {
        WifiAudioRole.entries.firstOrNull { it.id == roleId } ?: WifiAudioRole.RECEIVE
    }
    val selectedSource = if (state.isActive || state.isStarting) {
        state.source
    } else {
        WifiAudioSource.entries.firstOrNull { it.id == sourceId } ?: WifiAudioSource.MICROPHONE
    }
    val parsedPort = portDraft.toIntOrNull()?.coerceIn(1024, 65535) ?: WifiAudioPacketCodec.DEFAULT_PORT

    val summaryText = when {
        state.isActive && state.role == WifiAudioRole.RECEIVE ->
            stringResource(R.string.wifi_audio_summary_rx, state.kbps)
        state.isActive && state.role == WifiAudioRole.SEND ->
            stringResource(R.string.wifi_audio_summary_tx, state.kbps)
        else -> stringResource(R.string.wifi_audio_summary_idle)
    }

    val animatedLevel by animateFloatAsState(
        targetValue = state.levelFraction.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 120),
        label = "wifiAudioLevel"
    )

    CollapsibleLinkCard(
        title = stringResource(R.string.wifi_audio_title),
        icon = Icons.Filled.GraphicEq,
        testTag = "link_card_wifi_audio",
        initiallyExpanded = initiallyExpanded,
        collapsedSummary = summaryText,
        modifier = modifier
    ) {
        Text(
            text = stringResource(R.string.wifi_audio_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))

        // Role selector: Receive (Other -> This) vs Send (This -> Other)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            FilterChip(
                selected = selectedRole == WifiAudioRole.RECEIVE,
                enabled = !state.isActive && !state.isStarting,
                onClick = { roleId = WifiAudioRole.RECEIVE.id },
                leadingIcon = {
                    Icon(Icons.Filled.Speaker, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                label = { Text(stringResource(R.string.wifi_audio_role_receive), maxLines = 1, softWrap = false) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("wifi_audio_role_receive")
            )
            FilterChip(
                selected = selectedRole == WifiAudioRole.SEND,
                enabled = !state.isActive && !state.isStarting,
                onClick = { roleId = WifiAudioRole.SEND.id },
                leadingIcon = {
                    Icon(Icons.Filled.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                label = { Text(stringResource(R.string.wifi_audio_role_send), maxLines = 1, softWrap = false) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("wifi_audio_role_send")
            )
        }

        Spacer(Modifier.height(8.dp))

        // Unambiguous direction banner showing exact audio flow
        val isReceiveRole = selectedRole == WifiAudioRole.RECEIVE
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (isReceiveRole) {
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            },
            border = BorderStroke(
                1.dp,
                if (isReceiveRole) MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                else MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("wifi_audio_direction_banner")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = stringResource(
                        if (isReceiveRole) R.string.wifi_audio_dir_rx_title else R.string.wifi_audio_dir_tx_title
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (isReceiveRole) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    }
                )
                Text(
                    text = stringResource(
                        if (isReceiveRole) R.string.wifi_audio_dir_rx_desc else R.string.wifi_audio_dir_tx_desc
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isReceiveRole) {
                        MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    }
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // Role-specific configuration
        AnimatedVisibility(visible = selectedRole == WifiAudioRole.RECEIVE) {
            val endpointLabel = if (state.localIp.isNotBlank()) "${state.localIp}:$parsedPort" else "UDP :$parsedPort"
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.wifi_audio_listen_endpoint),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = endpointLabel,
                            style = MonoTextStyle,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("wifi_audio_local_endpoint")
                        )
                    }
                    IconButton(
                        onClick = onRefreshIp,
                        modifier = Modifier.testTag("wifi_audio_refresh_ip_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.action_refresh),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = { copyToClipboard(endpointLabel) },
                        modifier = Modifier.testTag("wifi_audio_copy_endpoint_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = stringResource(R.string.wifi_audio_copy_endpoint),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        AnimatedVisibility(visible = selectedRole == WifiAudioRole.SEND) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    FilterChip(
                        selected = selectedSource == WifiAudioSource.SYSTEM_AUDIO,
                        enabled = !state.isActive && !state.isStarting && state.supportsSystemAudioCapture,
                        onClick = { sourceId = WifiAudioSource.SYSTEM_AUDIO.id },
                        leadingIcon = {
                            Icon(Icons.Filled.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = {
                            Text(
                                text = if (state.supportsSystemAudioCapture) {
                                    stringResource(R.string.wifi_audio_source_system)
                                } else {
                                    stringResource(R.string.wifi_audio_source_system_api29)
                                },
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("wifi_audio_source_system")
                    )
                    FilterChip(
                        selected = selectedSource == WifiAudioSource.MICROPHONE,
                        enabled = !state.isActive && !state.isStarting,
                        onClick = { sourceId = WifiAudioSource.MICROPHONE.id },
                        leadingIcon = {
                            Icon(Icons.Filled.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text(stringResource(R.string.wifi_audio_source_mic), maxLines = 1, softWrap = false) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("wifi_audio_source_mic")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = targetHostDraft,
                        onValueChange = { targetHostDraft = it },
                        enabled = !state.isActive && !state.isStarting,
                        label = { Text(stringResource(R.string.wifi_audio_target_ip_label), maxLines = 1) },
                        placeholder = { Text("192.168.1.42") },
                        singleLine = true,
                        textStyle = MonoTextStyle,
                        modifier = Modifier
                            .weight(1.7f)
                            .testTag("wifi_audio_target_ip_input")
                    )
                    OutlinedTextField(
                        value = portDraft,
                        onValueChange = { raw -> portDraft = raw.filter { it.isDigit() }.take(5) },
                        enabled = !state.isActive && !state.isStarting,
                        label = { Text(stringResource(R.string.wifi_audio_port_label), maxLines = 1) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        textStyle = MonoTextStyle,
                        modifier = Modifier
                            .weight(0.9f)
                            .testTag("wifi_audio_port_input")
                    )
                }

                if (suggestedPeerIp.isNotBlank() && targetHostDraft.trim() != suggestedPeerIp.trim() && !state.isActive) {
                    OutlinedButton(
                        onClick = { targetHostDraft = suggestedPeerIp.trim() },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("wifi_audio_use_peer_btn")
                    ) {
                        Text(
                            text = stringResource(R.string.wifi_audio_use_peer_fmt, suggestedPeerIp.trim()),
                            style = MonoTextStyle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Quality / latency chips
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (selectedRole == WifiAudioRole.RECEIVE && !state.isActive) {
                OutlinedTextField(
                    value = portDraft,
                    onValueChange = { raw -> portDraft = raw.filter { it.isDigit() }.take(5) },
                    label = { Text(stringResource(R.string.wifi_audio_port_label), maxLines = 1) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = MonoTextStyle,
                    modifier = Modifier
                        .width(104.dp)
                        .testTag("wifi_audio_rx_port_input")
                )
            }
            if (selectedRole == WifiAudioRole.SEND) {
                FilterChip(
                    selected = sampleRateHz == 48_000,
                    enabled = !state.isActive && !state.isStarting,
                    onClick = { sampleRateHz = if (sampleRateHz == 48_000) 24_000 else 48_000 },
                    label = { Text(if (sampleRateHz == 48_000) "48 kHz" else "24 kHz", style = MonoTextStyle, maxLines = 1) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                FilterChip(
                    selected = stereo,
                    enabled = !state.isActive && !state.isStarting,
                    onClick = { stereo = !stereo },
                    label = {
                        Text(
                            text = if (stereo) stringResource(R.string.wifi_audio_stereo) else stringResource(R.string.wifi_audio_mono),
                            maxLines = 1
                        )
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                FilterChip(
                    selected = lowLatency,
                    enabled = !state.isActive && !state.isStarting,
                    onClick = { lowLatency = !lowLatency },
                    label = { Text(stringResource(R.string.wifi_audio_low_lat), maxLines = 1) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                FilterChip(
                    selected = selectedCodec == WifiAudioCodec.AAC,
                    enabled = !state.isActive && !state.isStarting,
                    onClick = {
                        codecId = if (selectedCodec == WifiAudioCodec.AAC) WifiAudioCodec.PCM.id else WifiAudioCodec.AAC.id
                    },
                    label = {
                        Text(
                            text = if (selectedCodec == WifiAudioCodec.AAC) "AAC ~96k" else "PCM Raw",
                            style = MonoTextStyle,
                            maxLines = 1
                        )
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("wifi_audio_codec_chip")
                )
            }
        }

        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.audio_delay_label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            val canEditDelay = !state.isActive || state.role == WifiAudioRole.RECEIVE
            WifiAudioPacketCodec.DELAY_PRESETS_MS.forEach { presetMs ->
                FilterChip(
                    selected = activeDelayMs == presetMs,
                    enabled = canEditDelay,
                    onClick = {
                        delayMs = presetMs
                        onSetDelayMs(presetMs)
                    },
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
                        .testTag("wifi_audio_delay_$presetMs")
                )
            }
        }

        // Live meter + Mute + Gain when active
        AnimatedVisibility(visible = state.isActive || state.isStarting) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                val lowColor = MaterialTheme.colorScheme.primary
                val midColor = MaterialTheme.colorScheme.secondary
                val peakColor = MaterialTheme.colorScheme.error
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .testTag("wifi_audio_level_meter")
                ) {
                    val r = CornerRadius(size.height / 2f, size.height / 2f)
                    drawRoundRect(color = trackColor, cornerRadius = r)
                    val fillW = (size.width * animatedLevel).coerceIn(0f, size.width)
                    if (fillW > 2f) {
                        val barColor = when {
                            animatedLevel > 0.85f -> peakColor
                            animatedLevel > 0.6f -> midColor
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

                val packetCount = if (state.role == WifiAudioRole.SEND) state.packetsSent else state.packetsReceived
                Text(
                    text = "${state.kbps} kbps · ${packetCount} pkts · ${state.packetsDropped} drop · ~${state.latencyEstimateMs} ms",
                    style = MonoTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("wifi_audio_telemetry")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = { onSetMuted(!state.isMuted) },
                        modifier = Modifier.testTag("wifi_audio_mute_btn")
                    ) {
                        Icon(
                            imageVector = if (state.isMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                            contentDescription = stringResource(R.string.wifi_audio_mute),
                            tint = if (state.isMuted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = state.gainPct.toFloat(),
                        onValueChange = { onSetGainPct(it.roundToInt()) },
                        valueRange = 0f..200f,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("wifi_audio_gain_slider")
                    )
                    Text(
                        text = "${state.gainPct}%",
                        style = MonoTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (!state.error.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = state.error.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag("wifi_audio_error_text")
            )
        } else if (state.statusDetail.isNotBlank() && state.statusDetail != "Standby") {
            Spacer(Modifier.height(6.dp))
            Text(
                text = state.statusDetail,
                style = MaterialTheme.typography.bodySmall,
                color = if (state.isActive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(Modifier.height(10.dp))

        Button(
            onClick = {
                if (state.isActive || state.isStarting) {
                    onStop()
                } else {
                    val cfg = WifiAudioConfig(
                        role = selectedRole,
                        source = selectedSource,
                        targetHost = targetHostDraft.trim(),
                        port = parsedPort,
                        sampleRateHz = sampleRateHz,
                        stereo = stereo,
                        gainPct = state.gainPct,
                        muted = state.isMuted,
                        lowLatency = lowLatency,
                        delayMs = delayMs,
                        codec = selectedCodec
                    )
                    if (selectedRole == WifiAudioRole.RECEIVE) {
                        onStartReceiver(cfg)
                    } else {
                        onStartSender(cfg)
                    }
                }
            },
            enabled = state.isActive || state.isStarting ||
                selectedRole == WifiAudioRole.RECEIVE ||
                targetHostDraft.isNotBlank(),
            colors = if (state.isActive || state.isStarting) {
                ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            } else {
                ButtonDefaults.buttonColors()
            },
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("wifi_audio_toggle_btn")
        ) {
            Icon(
                imageVector = if (state.isActive || state.isStarting) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = when {
                    state.isActive || state.isStarting -> stringResource(R.string.wifi_audio_stop_btn)
                    selectedRole == WifiAudioRole.RECEIVE -> stringResource(R.string.wifi_audio_start_receive_btn)
                    else -> stringResource(R.string.wifi_audio_start_send_btn)
                },
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
        }

        if (showSndcpySection) {
        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(12.dp))

        // TV / Target sndcpy Helper (GitHub Download -> Wireless ADB Install, Hide on TV, Uninstall)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(
                1.dp,
                if (sndcpyRemoteStatus.isInstalled == true) MaterialTheme.colorScheme.secondary
                else MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("wifi_audio_sndcpy_section")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.MusicNote,
                        contentDescription = null,
                        tint = if (sndcpyRemoteStatus.isInstalled == true) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.wifi_audio_sndcpy_tv_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onRefreshSndcpyStatus,
                        enabled = isAdbConnected && !sndcpyRemoteStatus.isBusy,
                        modifier = Modifier.testTag("wifi_audio_sndcpy_refresh_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.wifi_audio_sndcpy_tv_refresh_cd),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.wifi_audio_sndcpy_tv_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                val badgeText = when {
                    !sndcpyRemoteStatus.error.isNullOrBlank() -> sndcpyRemoteStatus.error.orEmpty()
                    sndcpyRemoteStatus.statusMessage.isNotBlank() -> sndcpyRemoteStatus.statusMessage
                    !isAdbConnected -> stringResource(R.string.wifi_audio_sndcpy_tv_connect_hint)
                    sndcpyRemoteStatus.isInstalled == true && sndcpyRemoteStatus.isHiddenOnLauncher ->
                        stringResource(R.string.wifi_audio_sndcpy_tv_status_hidden)
                    sndcpyRemoteStatus.isInstalled == true ->
                        stringResource(R.string.wifi_audio_sndcpy_tv_status_installed)
                    sndcpyRemoteStatus.isInstalled == false ->
                        stringResource(R.string.wifi_audio_sndcpy_tv_status_missing)
                    else -> ""
                }
                if (badgeText.isNotBlank()) {
                    Text(
                        text = badgeText,
                        style = MonoTextStyle,
                        color = when {
                            !sndcpyRemoteStatus.error.isNullOrBlank() -> MaterialTheme.colorScheme.error
                            sndcpyRemoteStatus.isInstalled == true -> MaterialTheme.colorScheme.secondary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("wifi_audio_sndcpy_status")
                    )
                }

                DockCompactPrimaryButton(
                    onClick = onDownloadAndInstallSndcpy,
                    enabled = isAdbConnected && !sndcpyRemoteStatus.isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wifi_audio_sndcpy_install_btn")
                ) {
                    if (sndcpyRemoteStatus.isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.wifi_audio_sndcpy_tv_install_btn),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FilterChip(
                        selected = false,
                        onClick = onOpenSndcpyGitHub,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = stringResource(R.string.wifi_audio_sndcpy_tv_github_btn),
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("wifi_audio_sndcpy_github_btn")
                    )
                    FilterChip(
                        selected = false,
                        enabled = isAdbConnected && !sndcpyRemoteStatus.isBusy,
                        onClick = onPickSndcpyApk,
                        label = {
                            Text(
                                text = stringResource(R.string.wifi_audio_sndcpy_tv_pick_apk_btn),
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("wifi_audio_sndcpy_pick_apk_btn")
                    )
                    FilterChip(
                        selected = sndcpyRemoteStatus.isHiddenOnLauncher,
                        enabled = isAdbConnected && !sndcpyRemoteStatus.isBusy,
                        onClick = { onToggleSndcpyHiddenOnTv(!sndcpyRemoteStatus.isHiddenOnLauncher) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Tv,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = stringResource(
                                    if (sndcpyRemoteStatus.isHiddenOnLauncher) {
                                        R.string.wifi_audio_sndcpy_tv_show_btn
                                    } else {
                                        R.string.wifi_audio_sndcpy_tv_hide_btn
                                    }
                                ),
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("wifi_audio_sndcpy_hide_toggle_btn")
                    )
                    FilterChip(
                        selected = sndcpyRemoteStatus.autoHideWhenIdle,
                        onClick = { onToggleSndcpyAutoHide(!sndcpyRemoteStatus.autoHideWhenIdle) },
                        label = {
                            Text(
                                text = stringResource(R.string.wifi_audio_sndcpy_tv_autohide_chip),
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("wifi_audio_sndcpy_autohide_chip")
                    )
                    FilterChip(
                        selected = false,
                        enabled = isAdbConnected && !sndcpyRemoteStatus.isBusy,
                        onClick = onUninstallSndcpyFromTv,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = stringResource(R.string.wifi_audio_sndcpy_tv_uninstall_btn),
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("wifi_audio_sndcpy_uninstall_btn")
                    )
                }
            }
        }
        }
    }
}
