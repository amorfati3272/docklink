package com.example.ui.screens

import android.view.MotionEvent
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.StayCurrentLandscape
import androidx.compose.material.icons.filled.StayCurrentPortrait
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.core.model.AspectRatioOption
import com.example.core.model.AudioCodecType
import com.example.core.model.CameraFacing
import com.example.core.model.CursorMode
import com.example.core.model.DisplayOrientation
import com.example.core.model.RemoteMode
import com.example.core.model.ResolutionLabelStyle
import com.example.core.model.ResolutionTier
import com.example.core.model.StreamConfig
import com.example.core.model.StreamTelemetry
import com.example.core.model.TargetAppEntry
import com.example.core.model.VideoCodecType
import com.example.ui.DockUiState
import com.example.ui.components.GameModeAppPickerCard
import com.example.ui.components.MachinedCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.TelemetryPill
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.MeshEmerald
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.TelemetryAmber
import kotlin.math.roundToInt

@Composable
fun StreamScreen(
    uiState: DockUiState,
    streamTelemetry: StreamTelemetry,
    connectedEndpoint: String?,
    resolutionLabelStyle: ResolutionLabelStyle,
    onAttachSurface: (Surface?) -> Unit,
    onStartStream: () -> Unit,
    onStopStream: () -> Unit,
    onSelectMode: (RemoteMode) -> Unit,
    onUpdateConfig: ((StreamConfig) -> StreamConfig) -> Unit,
    onLoadTargetApps: () -> Unit,
    onLaunchGameApp: (TargetAppEntry) -> Unit,
    onSendTouch: (Int, Float, Float) -> Unit,
    onSendKey: (Int) -> Unit,
    onSendText: (String) -> Unit,
    onTogglePower: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var showKeyboardDialog by remember { mutableStateOf(false) }
    var remoteText by remember { mutableStateOf("") }
    var targetScreenOn by remember { mutableStateOf(true) }

    if (showKeyboardDialog) {
        AlertDialog(
            onDismissRequest = { showKeyboardDialog = false },
            title = { Text("Remote Keyboard Injection", style = MaterialTheme.typography.headlineSmall) },
            text = {
                OutlinedTextField(
                    value = remoteText,
                    onValueChange = { remoteText = it },
                    label = { Text("Text to type on target") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("remote_text_dialog_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSendText(remoteText)
                        remoteText = ""
                        showKeyboardDialog = false
                    },
                    enabled = remoteText.isNotBlank(),
                    modifier = Modifier.testTag("remote_text_send_button")
                ) {
                    Text("Inject Text")
                }
            },
            dismissButton = {
                TextButton(onClick = { showKeyboardDialog = false }) { Text("Close") }
            }
        )
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 760.dp

        if (isWide) {
            // Side-by-side Landscape / Tablet Dock Layout: Viewport Left, Tuning & Diagnostics Right
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1.25f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StreamViewportCard(
                        uiState = uiState,
                        telemetry = streamTelemetry,
                        connectedEndpoint = connectedEndpoint,
                        onAttachSurface = onAttachSurface,
                        onStartStream = onStartStream,
                        onStopStream = onStopStream,
                        onSendTouch = onSendTouch,
                        modifier = Modifier.weight(1f)
                    )
                    RemoteControlBar(
                        onSendKey = onSendKey,
                        onOpenKeyboard = { showKeyboardDialog = true },
                        onTogglePower = {
                            targetScreenOn = !targetScreenOn
                            onTogglePower(targetScreenOn)
                        }
                    )
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        StreamTuningCard(
                            config = uiState.streamConfig,
                            aspectRatioOptions = uiState.aspectRatioOptions,
                            resolutionLabelStyle = resolutionLabelStyle,
                            serial = connectedEndpoint ?: uiState.selectedDevice?.let { "${it.host}:${it.adbPort}" } ?: "192.168.1.42:5555",
                            onSelectMode = onSelectMode,
                            onUpdateConfig = onUpdateConfig
                        )
                    }
                    if (uiState.streamConfig.mode == RemoteMode.GAME_MODE) {
                        item {
                            GameModeAppPickerCard(
                                targetApps = uiState.targetApps,
                                isLoadingApps = uiState.isLoadingApps,
                                selectedPackage = uiState.streamConfig.launchAppPackage,
                                isAdbConnected = connectedEndpoint != null,
                                onRefreshApps = onLoadTargetApps,
                                onLaunchApp = onLaunchGameApp
                            )
                        }
                    }
                }
            }
        } else {
            // Compact Portrait Phone Layout
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    StreamViewportCard(
                        uiState = uiState,
                        telemetry = streamTelemetry,
                        connectedEndpoint = connectedEndpoint,
                        onAttachSurface = onAttachSurface,
                        onStartStream = onStartStream,
                        onStopStream = onStopStream,
                        onSendTouch = onSendTouch,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 10f)
                    )
                }
                item {
                    RemoteControlBar(
                        onSendKey = onSendKey,
                        onOpenKeyboard = { showKeyboardDialog = true },
                        onTogglePower = {
                            targetScreenOn = !targetScreenOn
                            onTogglePower(targetScreenOn)
                        }
                    )
                }
                item {
                    StreamTuningCard(
                        config = uiState.streamConfig,
                        aspectRatioOptions = uiState.aspectRatioOptions,
                        resolutionLabelStyle = resolutionLabelStyle,
                        serial = connectedEndpoint ?: uiState.selectedDevice?.let { "${it.host}:${it.adbPort}" } ?: "192.168.1.42:5555",
                        onSelectMode = onSelectMode,
                        onUpdateConfig = onUpdateConfig
                    )
                }
                if (uiState.streamConfig.mode == RemoteMode.GAME_MODE) {
                    item {
                        GameModeAppPickerCard(
                            targetApps = uiState.targetApps,
                            isLoadingApps = uiState.isLoadingApps,
                            selectedPackage = uiState.streamConfig.launchAppPackage,
                            isAdbConnected = connectedEndpoint != null,
                            onRefreshApps = onLoadTargetApps,
                            onLaunchApp = onLaunchGameApp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StreamViewportCard(
    uiState: DockUiState,
    telemetry: StreamTelemetry,
    connectedEndpoint: String?,
    onAttachSurface: (Surface?) -> Unit,
    onStartStream: () -> Unit,
    onStopStream: () -> Unit,
    onSendTouch: (Int, Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = ObsidianBg,
        border = BorderStroke(
            1.5.dp,
            if (telemetry.isStreaming) SignalCyan else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            val isVideoMode = uiState.streamConfig.mode != RemoteMode.MIC_AUDIO

            val latestVideoW by rememberUpdatedState(
                (telemetry.videoWidth.takeIf { it > 0 } ?: uiState.streamConfig.width).toFloat().coerceAtLeast(1f)
            )
            val latestVideoH by rememberUpdatedState(
                (telemetry.videoHeight.takeIf { it > 0 } ?: uiState.streamConfig.height).toFloat().coerceAtLeast(1f)
            )
            val latestOnSendTouch by rememberUpdatedState(onSendTouch)

            // Zero-copy Hardware SurfaceView for MediaCodec output + Aspect-Ratio-Mapped Touch Passthrough
            if (isVideoMode) {
                AndroidView(
                    factory = { ctx ->
                        SurfaceView(ctx).apply {
                            holder.addCallback(object : SurfaceHolder.Callback {
                                override fun surfaceCreated(holder: SurfaceHolder) {
                                    onAttachSurface(holder.surface)
                                }

                                override fun surfaceChanged(holder: SurfaceHolder, f: Int, w: Int, h: Int) {
                                    onAttachSurface(holder.surface)
                                }

                                override fun surfaceDestroyed(holder: SurfaceHolder) {
                                    onAttachSurface(null)
                                }
                            })
                            setOnTouchListener { v, event ->
                                val vw = v.width.toFloat().coerceAtLeast(1f)
                                val vh = v.height.toFloat().coerceAtLeast(1f)
                                val videoAspect = latestVideoW / latestVideoH
                                val viewAspect = vw / vh
                                val drawW: Float
                                val drawH: Float
                                val offsetX: Float
                                val offsetY: Float
                                if (viewAspect > videoAspect) {
                                    drawH = vh
                                    drawW = vh * videoAspect
                                    offsetX = (vw - drawW) * 0.5f
                                    offsetY = 0f
                                } else {
                                    drawW = vw
                                    drawH = vw / videoAspect
                                    offsetX = 0f
                                    offsetY = (vh - drawH) * 0.5f
                                }
                                val nx = ((event.x - offsetX) / drawW.coerceAtLeast(1f)).coerceIn(0f, 1f)
                                val ny = ((event.y - offsetY) / drawH.coerceAtLeast(1f)).coerceIn(0f, 1f)
                                if (event.action == MotionEvent.ACTION_DOWN ||
                                    event.action == MotionEvent.ACTION_UP ||
                                    event.action == MotionEvent.ACTION_MOVE ||
                                    event.action == MotionEvent.ACTION_CANCEL
                                ) {
                                    latestOnSendTouch(event.action, nx, ny)
                                }
                                if (event.action == MotionEvent.ACTION_UP) {
                                    v.performClick()
                                }
                                true
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("stream_surface_view")
                )
            }

            // Standby or Mic Audio VU Meter Overlay
            if (!telemetry.isStreaming || uiState.streamConfig.mode == RemoteMode.MIC_AUDIO) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ObsidianBg.copy(alpha = if (telemetry.isStreaming) 0.88f else 0.72f))
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    if (uiState.streamConfig.mode == RemoteMode.MIC_AUDIO) {
                        Icon(
                            imageVector = Icons.Filled.Mic,
                            contentDescription = null,
                            tint = TelemetryAmber,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "AUDIO MODE • LOW-LATENCY PIPELINE",
                            style = MaterialTheme.typography.labelLarge,
                            color = TelemetryAmber
                        )
                        Spacer(Modifier.height(10.dp))
                        AudioLevelMeter(db = telemetry.audioLevelDb)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "${"%.1f".format(telemetry.audioLevelDb)} dBFS • ${uiState.streamConfig.audioCodec.label}",
                            style = MonoTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = uiState.streamConfig.mode.title.uppercase(),
                            style = MaterialTheme.typography.labelLarge,
                            color = SignalCyan
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = telemetry.statusDetail,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = connectedEndpoint?.let { "Target: $it" }
                                ?: uiState.selectedDevice?.let { "Selected: ${it.host}:${it.adbPort}" }
                                ?: "Select or connect a device in the Dock tab",
                            style = MonoTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    Button(
                        onClick = if (telemetry.isStreaming) onStopStream else onStartStream,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (telemetry.isStreaming) AlertCoral else SignalCyan,
                            contentColor = if (telemetry.isStreaming) Color.White else ObsidianBg
                        ),
                        modifier = Modifier.testTag("stream_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (telemetry.isStreaming) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (telemetry.isStreaming) stringResource(R.string.action_stop_stream)
                            else stringResource(R.string.action_start_stream),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Top HUD Telemetry Overlay
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    TelemetryPill(
                        label = telemetry.transportLabel,
                        dotColor = if (telemetry.isStreaming) MeshEmerald else MaterialTheme.colorScheme.outline
                    )
                    if (telemetry.isStreaming && isVideoMode) {
                        TelemetryPill(
                            label = "${"%.1f".format(telemetry.fps)} FPS",
                            dotColor = SignalCyan
                        )
                        TelemetryPill(
                            label = "${"%.1f".format(telemetry.decodeLatencyMs)} ms",
                            dotColor = if (telemetry.decodeLatencyMs <= 16f) MeshEmerald else TelemetryAmber
                        )
                        TelemetryPill(
                            label = "${"%.1f".format(telemetry.bitrateMbps)} Mbps",
                            dotColor = SignalCyan
                        )
                    }
                }

                if (telemetry.isStreaming && uiState.streamConfig.mode != RemoteMode.MIC_AUDIO) {
                    IconButton(
                        onClick = onStopStream,
                        modifier = Modifier.testTag("hud_stop_stream_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Stop,
                            contentDescription = stringResource(R.string.action_stop_stream),
                            tint = AlertCoral
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioLevelMeter(db: Float) {
    val norm = ((db + 60f) / 60f).coerceIn(0f, 1f)
    Canvas(
        modifier = Modifier
            .fillMaxWidth(0.75f)
            .height(14.dp)
    ) {
        val barCount = 24
        val gap = 4.dp.toPx()
        val barWidth = (size.width - gap * (barCount - 1)) / barCount
        val activeBars = (norm * barCount).roundToInt()
        for (i in 0 until barCount) {
            val color = when {
                i >= activeBars -> Color(0xFF1E293B)
                i > 19 -> AlertCoral
                i > 14 -> TelemetryAmber
                else -> MeshEmerald
            }
            drawRoundRect(
                color = color,
                topLeft = Offset(i * (barWidth + gap), 0f),
                size = Size(barWidth, size.height),
                cornerRadius = CornerRadius(4f, 4f)
            )
        }
    }
}

@Composable
private fun RemoteControlBar(
    onSendKey: (Int) -> Unit,
    onOpenKeyboard: () -> Unit,
    onTogglePower: () -> Unit
) {
    MachinedCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { onSendKey(4) },
                modifier = Modifier.testTag("remote_key_back")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_remote_back))
            }
            IconButton(
                onClick = { onSendKey(3) },
                modifier = Modifier.testTag("remote_key_home")
            ) {
                Icon(Icons.Filled.Home, contentDescription = stringResource(R.string.cd_remote_home))
            }
            IconButton(
                onClick = { onSendKey(187) },
                modifier = Modifier.testTag("remote_key_recents")
            ) {
                Icon(Icons.Filled.ViewCarousel, contentDescription = stringResource(R.string.cd_remote_recents))
            }
            IconButton(
                onClick = onOpenKeyboard,
                modifier = Modifier.testTag("remote_key_keyboard")
            ) {
                Icon(Icons.Filled.Keyboard, contentDescription = stringResource(R.string.cd_keyboard_input), tint = SignalCyan)
            }
            IconButton(
                onClick = { onSendKey(25) },
                modifier = Modifier.testTag("remote_key_voldown")
            ) {
                Icon(Icons.AutoMirrored.Filled.VolumeDown, contentDescription = stringResource(R.string.cd_remote_vol_down))
            }
            IconButton(
                onClick = { onSendKey(24) },
                modifier = Modifier.testTag("remote_key_volup")
            ) {
                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = stringResource(R.string.cd_remote_vol_up))
            }
            IconButton(
                onClick = onTogglePower,
                modifier = Modifier.testTag("remote_key_power")
            ) {
                Icon(Icons.Filled.PowerSettingsNew, contentDescription = stringResource(R.string.cd_remote_power), tint = TelemetryAmber)
            }
        }
    }
}

@Composable
private fun StreamTuningCard(
    config: StreamConfig,
    aspectRatioOptions: List<AspectRatioOption>,
    resolutionLabelStyle: ResolutionLabelStyle,
    serial: String,
    onSelectMode: (RemoteMode) -> Unit,
    onUpdateConfig: ((StreamConfig) -> StreamConfig) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val cmd = remember(config, serial) { config.buildScrcpyCommand(serial) }
    var customPanelTab by remember { mutableStateOf<CustomDisplayTab?>(null) }

    MachinedCard {
        SectionHeader(
            title = stringResource(R.string.section_hardware_pipeline),
            icon = Icons.Filled.Tune
        )
        Spacer(Modifier.height(10.dp))

        // Mode Switcher Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RemoteMode.entries.forEach { mode ->
                FilterChip(
                    selected = config.mode == mode,
                    onClick = { onSelectMode(mode) },
                    label = { Text(mode.shortLabel) },
                    modifier = Modifier.testTag("stream_mode_chip_${mode.id}")
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        when (config.mode) {
            RemoteMode.MIC_AUDIO -> {
                Text("Audio Codec", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AudioCodecType.entries.forEach { codec ->
                        FilterChip(
                            selected = config.audioCodec == codec,
                            onClick = { onUpdateConfig { it.copy(audioCodec = codec) } },
                            label = { Text(codec.label) }
                        )
                    }
                }
            }
            else -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Resolution, Ratio & Orientation", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Surface(
                        color = if (customPanelTab != null || config.isCustomResolution || config.aspectRatioOption.isCustom) {
                            SignalCyan.copy(alpha = 0.16f)
                        } else {
                            Color.Transparent
                        },
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(
                            1.dp,
                            if (customPanelTab != null) SignalCyan else SignalCyan.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable {
                                customPanelTab = if (customPanelTab == null) CustomDisplayTab.RESOLUTION else null
                            }
                            .testTag("resolution_readout_quick_edit")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("${config.width}×${config.height}", style = MonoTextStyle, color = SignalCyan)
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = stringResource(R.string.custom_res_tab),
                                tint = SignalCyan,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                // Base Resolution Tiers (labeled according to Settings: 480p-2160p, SD-UHD, or 1K-4K)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ResolutionTier.entries.forEach { tier ->
                        FilterChip(
                            selected = !config.isCustomResolution && config.resolutionTier == tier,
                            onClick = { onUpdateConfig { it.withDisplayGeometry(tier = tier) } },
                            label = { Text(tier.labelFor(resolutionLabelStyle), style = MonoTextStyle) },
                            modifier = Modifier.testTag("resolution_chip_${tier.id}")
                        )
                    }
                }

                // Aspect Ratio (Device Native merged if matching preset + 16:9, 18:9, 21:9) & Orientation
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    aspectRatioOptions.forEach { ratioOpt ->
                        FilterChip(
                            selected = config.aspectRatioOption.id == ratioOpt.id,
                            onClick = { onUpdateConfig { it.withDisplayGeometry(ratioOption = ratioOpt) } },
                            label = { Text(ratioOpt.label, style = MonoTextStyle) },
                            modifier = Modifier.testTag("aspect_ratio_chip_${ratioOpt.id}")
                        )
                    }
                    DisplayOrientation.entries.forEach { orient ->
                        FilterChip(
                            selected = config.orientation == orient,
                            onClick = { onUpdateConfig { it.withOrientation(orient) } },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (orient == DisplayOrientation.HORIZONTAL) {
                                        Icons.Filled.StayCurrentLandscape
                                    } else {
                                        Icons.Filled.StayCurrentPortrait
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(orient.label) },
                            modifier = Modifier.testTag("orientation_chip_${orient.id}")
                        )
                    }
                }

                AnimatedVisibility(visible = customPanelTab != null) {
                    val activeTab = customPanelTab ?: CustomDisplayTab.RESOLUTION
                    Column {
                        Spacer(Modifier.height(6.dp))
                        QuickCustomDisplayPanel(
                            config = config,
                            activeTab = activeTab,
                            onSelectTab = { customPanelTab = it },
                            onApplyCustomResolution = { w, h ->
                                onUpdateConfig { it.withCustomResolution(w, h) }
                            },
                            onApplyCustomRatio = { wPart, hPart ->
                                onUpdateConfig { it.withCustomAspectRatio(wPart, hPart) }
                            },
                            onApplyPresetRatio = { ratioOpt ->
                                onUpdateConfig { it.withDisplayGeometry(ratioOption = ratioOpt) }
                            },
                            onClose = { customPanelTab = null }
                        )
                        Spacer(Modifier.height(6.dp))
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(30, 60, 90, 120).forEach { fps ->
                        FilterChip(
                            selected = config.maxFps == fps,
                            onClick = { onUpdateConfig { it.copy(maxFps = fps) } },
                            label = { Text("${fps}fps", style = MonoTextStyle) }
                        )
                    }
                }

                if (config.mode == RemoteMode.VIRTUAL_DISPLAY || config.mode == RemoteMode.GAME_MODE) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(160, 240, 320, 420).forEach { dpi ->
                            FilterChip(
                                selected = config.dpi == dpi,
                                onClick = { onUpdateConfig { it.copy(dpi = dpi) } },
                                label = { Text("${dpi} DPI", style = MonoTextStyle) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CursorMode.entries.forEach { cursor ->
                            FilterChip(
                                selected = config.cursorMode == cursor,
                                onClick = { onUpdateConfig { it.copy(cursorMode = cursor) } },
                                label = { Text(cursor.label) },
                                modifier = Modifier.testTag("cursor_mode_${cursor.id}")
                            )
                        }
                    }
                }

                if (config.mode == RemoteMode.REMOTE_CAM) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CameraFacing.entries.forEach { facing ->
                            FilterChip(
                                selected = config.cameraFacing == facing,
                                onClick = { onUpdateConfig { it.copy(cameraFacing = facing) } },
                                label = { Text(facing.label) }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Video Bitrate", style = MaterialTheme.typography.bodyMedium)
                    Text("${config.bitrateMbps} Mbps", style = MonoTextStyle, color = SignalCyan)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(4, 8, 12, 16, 24, 32).forEach { mbps ->
                        FilterChip(
                            selected = config.bitrateMbps == mbps,
                            onClick = { onUpdateConfig { cfg -> cfg.copy(bitrateMbps = mbps) } },
                            label = { Text("${mbps}M", style = MonoTextStyle) },
                            modifier = Modifier.testTag("bitrate_chip_${mbps}m")
                        )
                    }
                }
                Slider(
                    value = config.bitrateMbps.toFloat(),
                    onValueChange = { onUpdateConfig { cfg -> cfg.copy(bitrateMbps = it.roundToInt()) } },
                    valueRange = 2f..32f,
                    steps = 29,
                    modifier = Modifier.testTag("bitrate_slider")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VideoCodecType.entries.forEach { codec ->
                        FilterChip(
                            selected = config.videoCodec == codec,
                            onClick = { onUpdateConfig { it.copy(videoCodec = codec) } },
                            label = { Text(codec.label) },
                            modifier = Modifier.testTag("video_codec_chip_${codec.id}")
                        )
                    }
                }
            }
        }

        if (config.mode == RemoteMode.MIRROR) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Turn Target Screen Off", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = config.turnScreenOff,
                    onCheckedChange = { onUpdateConfig { cfg -> cfg.copy(turnScreenOff = it) } }
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        // Generated scrcpy command card
        Surface(
            color = ObsidianBg,
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = cmd,
                    style = MonoTextStyle,
                    color = SignalCyan,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { clipboard.setText(AnnotatedString(cmd)) },
                    modifier = Modifier.testTag("copy_scrcpy_cmd_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = "Copy scrcpy profile command",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
