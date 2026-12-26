package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.cast.CastProtocol
import com.example.core.cast.CastReceiverConfig
import com.example.core.cast.CastReceiverState
import com.example.ui.icons.filled.Cast
import com.example.ui.icons.filled.ContentCopy
import com.example.ui.icons.filled.Fullscreen
import com.example.ui.icons.filled.Stop
import com.example.ui.icons.filled.Tv
import com.example.ui.theme.MonoTextStyle

/**
 * Multi-protocol Cast Receiver control card for HubScreen (AirPlay, Chromecast/DIAL,
 * DLNA/UPnP MediaRenderer, Miracast/WFD RTSP, and built-in LAN Web Caster).
 */
@Composable
fun CastReceiverCard(
    state: CastReceiverState,
    onStartReceiver: () -> Unit,
    onStopReceiver: () -> Unit,
    onOpenStage: () -> Unit,
    onCastManualUrl: (url: String, title: String?) -> Unit,
    onUpdateConfig: ((CastReceiverConfig) -> CastReceiverConfig) -> Unit,
    onOpenWebVideoCaster: () -> Unit = {},
    onNotify: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var settingsExpanded by rememberSaveable { mutableStateOf(false) }
    var deviceNameDraft by rememberSaveable(state.config.deviceName) {
        mutableStateOf(state.config.deviceName)
    }
    var quickUrlDraft by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(state.config.deviceName) {
        deviceNameDraft = state.config.deviceName
    }

    val accent = when {
        state.activeMedia != null -> MaterialTheme.colorScheme.secondary
        state.running -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outline
    }
    val statusBadge = when {
        state.activeMedia != null -> "RECEIVING"
        state.running -> "${state.activeProtocolCount} ACTIVE"
        else -> "STANDBY"
    }

    MachinedCard(
        borderColor = accent.copy(alpha = if (state.running) 0.55f else 0.30f),
        modifier = modifier.testTag("cast_receiver_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Cast,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "Cast Receiver",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "AirPlay · Cast/DIAL · DLNA · Miracast",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                TelemetryPill(
                    label = statusBadge,
                    dotColor = accent,
                    containerColor = accent.copy(alpha = 0.14f)
                )
            }

            // Protocol status pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                state.protocolStatuses.forEach { st ->
                    val pillColor = when {
                        st.active -> MaterialTheme.colorScheme.secondary
                        st.enabled -> MaterialTheme.colorScheme.onSurfaceVariant
                        else -> MaterialTheme.colorScheme.outline
                    }
                    TelemetryPill(
                        label = if (st.active) "${st.protocol.shortBadge} :${st.boundPort}" else st.protocol.shortBadge,
                        dotColor = pillColor,
                        containerColor = if (st.active) {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.48f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        }
                    )
                }
            }

            // Web Caster LAN URL banner when active
            state.webCasterUrl?.let { webUrl ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "LAN Web Caster & QR Sender",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = webUrl,
                                style = MonoTextStyle,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("DockLink Cast URL", webUrl))
                                onNotify("Copied $webUrl")
                            },
                            modifier = Modifier.testTag("cast_receiver_copy_url_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = "Copy Web Caster URL",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Active incoming media strip
            state.activeMedia?.let { media ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tv,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = media.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${media.protocol.displayName} · ${if (media.isPlaying) "Playing" else "Paused"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Primary action buttons (48.dp minimum touch targets)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { if (state.running) onStopReceiver() else onStartReceiver() },
                    colors = if (state.running) {
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        )
                    } else {
                        ButtonDefaults.buttonColors()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("cast_receiver_toggle_btn")
                ) {
                    Icon(
                        imageVector = if (state.running) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (state.running) "Stop" else "Start Receiver",
                        maxLines = 1,
                        softWrap = false
                    )
                }

                OutlinedButton(
                    onClick = onOpenStage,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("cast_receiver_stage_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Fullscreen,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Screen", maxLines = 1, softWrap = false)
                }

                IconButton(
                    onClick = { settingsExpanded = !settingsExpanded },
                    modifier = Modifier.testTag("cast_receiver_settings_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = "Cast Receiver Settings",
                        tint = if (settingsExpanded) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            // Collapsible Settings & Quick Cast Drawer
            AnimatedVisibility(visible = settingsExpanded) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    HorizontalDivider()

                    // Device broadcast name
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = deviceNameDraft,
                            onValueChange = { deviceNameDraft = it },
                            label = { Text("Receiver Name") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    val clean = deviceNameDraft.trim()
                                    if (clean.isNotBlank()) {
                                        onUpdateConfig { it.copy(deviceName = clean) }
                                    }
                                }
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("cast_receiver_name_input")
                        )
                        IconButton(
                            onClick = {
                                val clean = deviceNameDraft.trim()
                                if (clean.isNotBlank()) {
                                    onUpdateConfig { it.copy(deviceName = clean) }
                                    onNotify("Receiver renamed to $clean")
                                }
                            },
                            modifier = Modifier.testTag("cast_receiver_name_save_btn")
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = "Save receiver name")
                        }
                    }

                    // Protocol toggles
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = state.config.enableAirPlay,
                            onClick = { onUpdateConfig { it.copy(enableAirPlay = !it.enableAirPlay) } },
                            label = { Text("AirPlay") },
                            modifier = Modifier.testTag("cast_toggle_airplay")
                        )
                        FilterChip(
                            selected = state.config.enableGoogleCast,
                            onClick = { onUpdateConfig { it.copy(enableGoogleCast = !it.enableGoogleCast) } },
                            label = { Text("Cast / DIAL") },
                            modifier = Modifier.testTag("cast_toggle_google_cast")
                        )
                        FilterChip(
                            selected = state.config.enableDlna,
                            onClick = { onUpdateConfig { it.copy(enableDlna = !it.enableDlna) } },
                            label = { Text("DLNA / UPnP") },
                            modifier = Modifier.testTag("cast_toggle_dlna")
                        )
                        FilterChip(
                            selected = state.config.enableMiracast,
                            onClick = { onUpdateConfig { it.copy(enableMiracast = !it.enableMiracast) } },
                            label = { Text("Miracast") },
                            modifier = Modifier.testTag("cast_toggle_miracast")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Auto-open full-screen stage",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = "Display incoming AirPlay, DLNA, or Web Cast immediately",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = state.config.autoOpenIncomingMedia,
                            onCheckedChange = { checked ->
                                onUpdateConfig { it.copy(autoOpenIncomingMedia = checked) }
                            },
                            modifier = Modifier.testTag("cast_auto_open_switch")
                        )
                    }

                    // Quick cast URL bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = quickUrlDraft,
                            onValueChange = { quickUrlDraft = it },
                            label = { Text("Direct Video / Audio / Photo URL") },
                            placeholder = { Text("https://.../stream.m3u8 or .mp4") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Go
                            ),
                            keyboardActions = KeyboardActions(
                                onGo = {
                                    if (quickUrlDraft.isNotBlank()) {
                                        onCastManualUrl(quickUrlDraft.trim(), null)
                                        quickUrlDraft = ""
                                    }
                                }
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("cast_quick_url_input")
                        )
                        Button(
                            onClick = {
                                if (quickUrlDraft.isNotBlank()) {
                                    onCastManualUrl(quickUrlDraft.trim(), null)
                                    quickUrlDraft = ""
                                }
                            },
                            enabled = quickUrlDraft.isNotBlank(),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("cast_quick_url_send_btn")
                        ) {
                            Text("Cast")
                        }
                    }

                    // Web Video Caster Browser + System Wireless Display shortcuts
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenWebVideoCaster,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("cast_open_web_video_caster_btn")
                        ) {
                            Text("Web Video Caster", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Settings.ACTION_CAST_SETTINGS)
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }.onFailure {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Settings.ACTION_WIFI_SETTINGS)
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("cast_system_miracast_btn")
                        ) {
                            Text("System Cast", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    Text(
                        text = "Note: AirPlay 1 video/photo/RAOP, DIAL, DLNA MediaRenderer, and LAN Web Caster work directly. Apple FairPlay AirPlay 2 DRM and Google-signed CastV2 TLS attestation are restricted by OEM DRM.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
