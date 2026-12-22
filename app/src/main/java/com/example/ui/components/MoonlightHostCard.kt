package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.moonlight.MoonlightHostConfig
import com.example.core.moonlight.MoonlightHostState
import com.example.ui.icons.filled.Cast
import com.example.ui.icons.filled.Stop
import com.example.ui.theme.MonoTextStyle

/**
 * Embedded Sunshine / GameStream-compatible Moonlight Host control card.
 * Uses Android MediaProjection + H.264 MediaCodec + RTSP/RTP + mDNS `_nvstream._tcp.`
 * and dispatches remote input through DockLink's Embedded Local ADB / Shizuku bridge.
 */
@Composable
fun MoonlightHostServerCard(
    state: MoonlightHostState,
    onStartHost: () -> Unit,
    onStopHost: () -> Unit,
    onRotatePin: () -> Unit,
    onUpdateConfig: ((MoonlightHostConfig) -> MoonlightHostConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    val cfg = state.config
    val accent = when {
        state.isStreamingVideo -> MaterialTheme.colorScheme.secondary
        state.isRunning -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outline
    }
    val statusBadge = when {
        state.isStreamingVideo -> "LIVE ${state.activeFps} FPS"
        state.isRunning -> "HOSTING"
        else -> "STOPPED"
    }

    MachinedCard(
        modifier = modifier,
        borderColor = if (state.isRunning) accent.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
    ) {
        SectionHeader(
            title = stringResource(R.string.section_moonlight_host),
            icon = Icons.Filled.Cast,
            trailing = {
                TelemetryPill(label = statusBadge, dotColor = accent)
            }
        )

        Spacer(Modifier.height(6.dp))
        Text(
            text = if (state.isRunning) {
                "${state.statusDetail} · ${state.inputBackendLabel}"
            } else {
                "Host this Android screen to Moonlight clients over LAN/Tailnet (HTTP :${cfg.httpPort} · RTSP :${cfg.rtspPort} · mDNS _nvstream._tcp). Connect Embedded Shizuku / Local ADB for remote touch & keyboard input."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(10.dp))

        // Resolution & FPS quick chips (disabled while actively encoding)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                Triple("720p", 1280, 720),
                Triple("1080p", 1920, 1080),
                Triple("1440p", 2560, 1440)
            ).forEach { (label, w, h) ->
                FilterChip(
                    selected = cfg.width == w && cfg.height == h,
                    enabled = !state.isRunning,
                    onClick = { onUpdateConfig { it.copy(width = w, height = h) } },
                    label = { Text(label, style = MonoTextStyle) },
                    modifier = Modifier.testTag("moonlight_host_res_$label")
                )
            }
            listOf(30, 60).forEach { fps ->
                FilterChip(
                    selected = cfg.fps == fps,
                    enabled = !state.isRunning,
                    onClick = { onUpdateConfig { it.copy(fps = fps) } },
                    label = { Text("${fps}fps", style = MonoTextStyle) },
                    modifier = Modifier.testTag("moonlight_host_fps_$fps")
                )
            }
            listOf(8, 16, 25).forEach { mbps ->
                FilterChip(
                    selected = cfg.bitrateMbps == mbps,
                    enabled = !state.isRunning,
                    onClick = { onUpdateConfig { it.copy(bitrateMbps = mbps) } },
                    label = { Text("${mbps}M", style = MonoTextStyle) },
                    modifier = Modifier.testTag("moonlight_host_bitrate_$mbps")
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Endpoint + Pairing PIN readout box
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "${state.lanIp}:${cfg.httpPort}  •  PIN ${state.pinCode}",
                        style = MonoTextStyle,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = buildString {
                            append("Paired: ${state.pairedClientsCount}")
                            append(" · mDNS: ${if (state.mdnsAdvertised) "ON" else "OFF"}")
                            if (state.encodedFrames > 0) append(" · Frames: ${state.encodedFrames}")
                            if (state.rtpPacketsSent > 0 || state.rtpPacketsFailed > 0) {
                                append(" · RTP TX ${state.rtpPacketsSent}")
                                if (state.rtpPacketsFailed > 0) append(" FAIL ${state.rtpPacketsFailed}")
                            }
                        },
                        style = MonoTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onRotatePin,
                    modifier = Modifier.testTag("moonlight_host_rotate_pin")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Rotate Moonlight Host PIN",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        state.lastError?.takeIf { it.isNotBlank() }?.let { errText ->
            Spacer(Modifier.height(6.dp))
            Text(
                text = errText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (state.isRunning) {
                OutlinedButton(
                    onClick = onStopHost,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("moonlight_host_stop_button")
                ) {
                    Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_stop_host), fontWeight = FontWeight.Bold)
                }
            } else {
                Button(
                    onClick = onStartHost,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("moonlight_host_start_button")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_start_host), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
