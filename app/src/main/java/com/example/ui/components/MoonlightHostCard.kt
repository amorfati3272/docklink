package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.moonlight.MoonlightHostConfig
import com.example.core.moonlight.MoonlightHostState
import com.example.ui.icons.filled.Cast
import com.example.ui.icons.filled.Stop
import com.example.ui.theme.MonoTextStyle

/**
 * Embedded Sunshine / GameStream-compatible Moonlight Host control card with integrated
 * PIN pairing, host identity/stream settings, and paired client management.
 */
@Composable
fun MoonlightHostServerCard(
    state: MoonlightHostState,
    onStartHost: () -> Unit,
    onStopHost: () -> Unit,
    onRotatePin: () -> Unit = {},
    onSubmitPin: (String, String) -> Unit = { _, _ -> },
    onCancelPairing: () -> Unit = {},
    onUnpairClient: (String) -> Unit = {},
    onUnpairAllClients: () -> Unit = {},
    onUpdateConfig: ((MoonlightHostConfig) -> MoonlightHostConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    val cfg = state.config
    var settingsExpanded by rememberSaveable { mutableStateOf(false) }
    var pinInput by rememberSaveable { mutableStateOf("") }
    var clientNameInput by rememberSaveable { mutableStateOf("") }
    var hostNameDraft by rememberSaveable(cfg.hostName) { mutableStateOf(cfg.hostName) }

    LaunchedEffect(cfg.hostName) {
        hostNameDraft = cfg.hostName
    }

    val accent = when {
        state.pendingPairRequest != null -> MaterialTheme.colorScheme.tertiary
        state.isStreamingVideo -> MaterialTheme.colorScheme.secondary
        state.isRunning -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outline
    }
    val statusBadge = when {
        state.pendingPairRequest != null -> "PAIRING"
        state.isStreamingVideo -> "LIVE ${state.activeFps} FPS"
        state.isRunning -> "HOSTING"
        else -> "STOPPED"
    }

    val submitPinAction = {
        val cleanPin = pinInput.filter(Char::isDigit).take(4)
        if (cleanPin.length == 4) {
            onSubmitPin(cleanPin, clientNameInput.trim())
            pinInput = ""
            clientNameInput = ""
        }
    }

    MachinedCard(
        modifier = modifier,
        borderColor = when {
            state.pendingPairRequest != null -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.7f)
            state.isRunning -> accent.copy(alpha = 0.55f)
            else -> MaterialTheme.colorScheme.outlineVariant
        }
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
                "Host this Android screen to Moonlight clients over LAN/Tailnet. Start hosting, select this device in Moonlight, then enter the 4-digit PIN below."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(10.dp))

        // Host endpoint & live telemetry strip
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "${cfg.hostName}  •  ${state.lanIp}:${cfg.httpPort}",
                    style = MonoTextStyle,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append("${cfg.width}x${cfg.height}@${cfg.fps} · ${cfg.bitrateMbps}M")
                        append(" · Paired ${state.pairedClientsCount}")
                        append(" · mDNS ${if (state.mdnsAdvertised) "ON" else "OFF"}")
                        if (state.encodedFrames > 0) append(" · Frames ${state.encodedFrames}")
                        if (state.rtpPacketsSent > 0 || state.rtpPacketsFailed > 0) {
                            append(" · RTP ${state.rtpPacketsSent}")
                            if (state.rtpPacketsFailed > 0) append("/F:${state.rtpPacketsFailed}")
                        }
                    },
                    style = MonoTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Integrated Moonlight PIN Pairing panel (shown while running or awaiting a PIN)
        AnimatedVisibility(
            visible = state.isRunning || state.pendingPairRequest != null || state.armedPinCode != null,
            enter = DockMotion.panelEnter,
            exit = DockMotion.panelExit
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                state.pendingPairRequest?.let { req ->
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Incoming pairing request",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Text(
                                    text = "${req.deviceName.ifBlank { "Moonlight Client" }} (${req.clientIp}) — enter its 4-digit PIN",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                            IconButton(
                                onClick = onCancelPairing,
                                modifier = Modifier.testTag("moonlight_host_cancel_pair")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Cancel pairing request",
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }
                } ?: state.armedPinCode?.let { armed ->
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "PIN $armed armed — tap ${cfg.hostName} in Moonlight",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = onCancelPairing,
                                modifier = Modifier.testTag("moonlight_host_cancel_armed_pin")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Clear armed PIN",
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { raw -> pinInput = raw.filter(Char::isDigit).take(4) },
                        label = { Text("Moonlight PIN") },
                        placeholder = { Text("4 digits") },
                        singleLine = true,
                        textStyle = MonoTextStyle.copy(fontWeight = FontWeight.Bold),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { submitPinAction() }),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("moonlight_host_pin_input")
                    )
                    Button(
                        onClick = submitPinAction,
                        enabled = pinInput.length == 4,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("moonlight_host_pair_pin_button")
                    ) {
                        Text(stringResource(R.string.action_pair), fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                }

                OutlinedTextField(
                    value = clientNameInput,
                    onValueChange = { clientNameInput = it.take(40) },
                    label = { Text("Client Name (optional)") },
                    placeholder = { Text("e.g. Living Room TV") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("moonlight_host_client_name_input")
                )

                state.pairingFeedback?.takeIf { it.isNotBlank() }?.let { feedback ->
                    Text(
                        text = feedback,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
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

        // Primary Start/Stop + Integrated Host Settings toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (state.isRunning) {
                OutlinedButton(
                    onClick = onStopHost,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("moonlight_host_stop_button")
                ) {
                    Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_stop_host), fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
            } else {
                Button(
                    onClick = onStartHost,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("moonlight_host_start_button")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_start_host), fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
            }

            HubSettingsToggleButton(
                expanded = settingsExpanded,
                onClick = { settingsExpanded = !settingsExpanded },
                testTag = "moonlight_host_settings_toggle"
            )
        }

        // Integrated Host Settings Drawer (Host Name, Stream Profile, Ports, Paired Clients)
        AnimatedVisibility(
            visible = settingsExpanded,
            enter = DockMotion.panelEnter,
            exit = DockMotion.panelExit
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                // Host Name
                Text(
                    text = "Host Identity",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = hostNameDraft,
                        onValueChange = { hostNameDraft = it.take(32) },
                        enabled = !state.isRunning,
                        label = { Text("Host Name") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("moonlight_host_name_input")
                    )
                    OutlinedButton(
                        onClick = {
                            val trimmed = hostNameDraft.trim()
                            if (trimmed.isNotEmpty()) {
                                onUpdateConfig { it.copy(hostName = trimmed) }
                            }
                        },
                        enabled = !state.isRunning && hostNameDraft.trim().isNotEmpty() && hostNameDraft.trim() != cfg.hostName,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("moonlight_host_name_save")
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save", maxLines = 1, softWrap = false)
                    }
                }
                if (state.isRunning) {
                    Text(
                        text = "Stop the host to edit host name or stream profile.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Stream Profile (Resolution, FPS, Bitrate)
                Text(
                    text = "Stream Profile",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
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
                    listOf(8, 12, 16, 25).forEach { mbps ->
                        FilterChip(
                            selected = cfg.bitrateMbps == mbps,
                            enabled = !state.isRunning,
                            onClick = { onUpdateConfig { it.copy(bitrateMbps = mbps) } },
                            label = { Text("${mbps}M", style = MonoTextStyle) },
                            modifier = Modifier.testTag("moonlight_host_bitrate_$mbps")
                        )
                    }
                }

                // Ports & Transport Info
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "HTTP :${cfg.httpPort} · HTTPS :${cfg.httpsPort} · RTSP :${cfg.rtspPort}",
                            style = MonoTextStyle,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Video UDP :${cfg.videoPort} · Control :${cfg.controlPort} · Input: ${state.inputBackendLabel}",
                            style = MonoTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Paired Clients management
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Paired Clients (${state.pairedClients.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (state.pairedClients.isNotEmpty()) {
                        OutlinedButton(
                            onClick = onUnpairAllClients,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("moonlight_host_unpair_all")
                        ) {
                            Text("Unpair All", maxLines = 1, softWrap = false)
                        }
                    }
                }

                if (state.pairedClients.isEmpty()) {
                    Text(
                        text = "No paired Moonlight clients yet. Start the host, tap this device in Moonlight, and enter the 4-digit PIN shown on the client.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.pairedClients.forEach { client ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = client.name.ifBlank { "Moonlight Client" },
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = buildString {
                                                if (client.clientIp.isNotBlank()) {
                                                    append(client.clientIp)
                                                    append(" · ")
                                                }
                                                append(client.uniqueId.take(12))
                                            },
                                            style = MonoTextStyle,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = { onUnpairClient(client.uniqueId) },
                                        modifier = Modifier.testTag("moonlight_host_unpair_${client.uniqueId}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Unpair ${client.name}",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
