package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.example.core.model.AspectRatioOption
import com.example.core.model.AudioCodecType
import com.example.core.model.CursorMode
import com.example.core.model.RemoteMode
import com.example.core.model.StreamConfig
import com.example.core.model.VideoCodecType
import com.example.ui.theme.MonoTextStyle
import java.util.Locale
import kotlin.math.roundToInt

private val ALIGNMENT_STEPS = listOf(2 to "2px", 8 to "8px", 16 to "16px")
private val SCALE_FACTORS = listOf(0.5f to "0.5×", 0.75f to "0.75×", 1.25f to "1.25×", 1.5f to "1.5×", 2f to "2×")

/**
 * Merged Display & Pipeline Tuning panel:
 * - Custom resolution, aspect ratio, pixel alignment, aspect-lock scaling (when supported)
 * - Structured controls for Video Bitrate presets, Video/Audio Codec, FPS, DPI stepper & custom input, Cursor Mode, and scrcpy Port.
 */
@Composable
fun QuickCustomDisplayPanel(
    config: StreamConfig,
    onApplyCustomResolution: (width: Int, height: Int, alignStep: Int) -> Unit,
    onApplyCustomRatio: (widthPart: Float, heightPart: Float, alignStep: Int) -> Unit,
    onSetDpi: (Int) -> Unit,
    onSetMaxFps: (Int) -> Unit,
    onSetBitrate: (Float) -> Unit = {},
    onSetVideoCodec: (VideoCodecType) -> Unit = {},
    onSetAudioCodec: (AudioCodecType) -> Unit = {},
    onSetCursorMode: (CursorMode) -> Unit = {},
    onSetScrcpyPort: (Int) -> Unit = {},
    onResetToStandard: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var widthInput by remember { mutableStateOf(config.width.toString()) }
    var heightInput by remember { mutableStateOf(config.height.toString()) }
    var ratioWInput by remember { mutableStateOf(config.aspectRatioOption.widthRatio.toString()) }
    var ratioHInput by remember { mutableStateOf(config.aspectRatioOption.heightRatio.toString()) }
    var dpiInput by remember { mutableStateOf(if (config.dpi > 0) config.dpi.toString() else "") }
    var fpsInput by remember { mutableStateOf(config.maxFps.toString()) }
    var bitrateInput by remember {
        mutableStateOf(
            if (config.bitrateMbps <= 0f) ""
            else if (config.bitrateMbps % 1f == 0f) config.bitrateMbps.roundToInt().toString()
            else String.format(Locale.US, "%.1f", config.bitrateMbps)
        )
    }
    var portInput by remember { mutableStateOf(config.scrcpyPort.toString()) }
    var alignStep by remember { mutableIntStateOf(8) }
    var lockAspectRatio by remember { mutableStateOf(false) }

    LaunchedEffect(config.width, config.height) {
        widthInput = config.width.toString()
        heightInput = config.height.toString()
    }
    LaunchedEffect(config.aspectRatioOption.id) {
        ratioWInput = config.aspectRatioOption.widthRatio.toString()
        ratioHInput = config.aspectRatioOption.heightRatio.toString()
    }
    LaunchedEffect(config.dpi) {
        dpiInput = if (config.dpi > 0) config.dpi.toString() else ""
    }
    LaunchedEffect(config.maxFps) {
        fpsInput = config.maxFps.toString()
    }
    LaunchedEffect(config.bitrateMbps) {
        bitrateInput = if (config.bitrateMbps <= 0f) {
            ""
        } else if (config.bitrateMbps % 1f == 0f) {
            config.bitrateMbps.roundToInt().toString()
        } else {
            String.format(Locale.US, "%.1f", config.bitrateMbps)
        }
    }
    LaunchedEffect(config.scrcpyPort) {
        portInput = config.scrcpyPort.toString()
    }

    val activeRatioW = (ratioWInput.trim().replace(',', '.').toFloatOrNull() ?: config.aspectRatioOption.widthRatio.toFloat()).coerceAtLeast(1f)
    val activeRatioH = (ratioHInput.trim().replace(',', '.').toFloatOrNull() ?: config.aspectRatioOption.heightRatio.toFloat()).coerceAtLeast(1f)

    val parsedW = widthInput.trim().toIntOrNull()
    val parsedH = heightInput.trim().toIntOrNull()
    val validRes = parsedW != null && parsedH != null && parsedW >= 200 && parsedH >= 200
    val alignedPreviewW = parsedW?.let { StreamConfig.alignToStep(it, alignStep) }
    val alignedPreviewH = parsedH?.let { StreamConfig.alignToStep(it, alignStep) }

    val parsedRatioW = ratioWInput.trim().replace(',', '.').toFloatOrNull()
    val parsedRatioH = ratioHInput.trim().replace(',', '.').toFloatOrNull()
    val validRatio = parsedRatioW != null && parsedRatioH != null && parsedRatioW > 0f && parsedRatioH > 0f
    val previewRatioConfig = remember(config.resolutionTier, config.orientation, parsedRatioW, parsedRatioH, alignStep) {
        if (validRatio && parsedRatioW != null && parsedRatioH != null) {
            config.withCustomAspectRatio(parsedRatioW, parsedRatioH, alignStep)
        } else {
            null
        }
    }

    val supportsCustomGeometry = config.mode != RemoteMode.MIRROR && config.mode != RemoteMode.MIC_AUDIO
    val supportsCustomDpi = config.mode == RemoteMode.VIRTUAL_DISPLAY || config.mode == RemoteMode.GAME_MODE
    val supportsVideoTuning = config.mode != RemoteMode.MIC_AUDIO
    val supportsAudioCodec = config.mode == RemoteMode.VIRTUAL_DISPLAY || config.mode == RemoteMode.MIC_AUDIO
    val supportsCursor = config.mode == RemoteMode.VIRTUAL_DISPLAY ||
        config.mode == RemoteMode.MIRROR ||
        config.mode == RemoteMode.GAME_MODE

    val megapixelsText = remember(alignedPreviewW, alignedPreviewH, config.width, config.height) {
        val w = alignedPreviewW ?: config.width
        val h = alignedPreviewH ?: config.height
        String.format(Locale.US, "%.2f MP", (w.toLong() * h.toLong()) / 1_000_000f)
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("quick_custom_display_panel")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header + Reset + Close
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.custom_panel_title_tune),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = {
                        onResetToStandard()
                        alignStep = 8
                        lockAspectRatio = false
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("custom_display_reset_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.action_reset))
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("close_custom_display_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.cd_close_custom_display),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (supportsCustomGeometry) {
                // Live Display Summary Readout
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val summaryW = alignedPreviewW ?: config.width
                    val summaryH = alignedPreviewH ?: config.height
                    val summaryRatio = AspectRatioOption.fromDimensions(summaryW, summaryH).label
                    val orientLabel = stringResource(
                        if (summaryW >= summaryH) R.string.custom_orient_landscape else R.string.custom_orient_portrait
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${summaryW}×${summaryH} • $summaryRatio",
                            style = MonoTextStyle,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "$megapixelsText • $orientLabel",
                            style = MonoTextStyle,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }

                // 1. Custom Resolution Section
                Text(
                    text = stringResource(R.string.custom_res_section),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = widthInput,
                        onValueChange = { raw ->
                            val cleaned = raw.filter { it.isDigit() }.take(4)
                            widthInput = cleaned
                            if (lockAspectRatio) {
                                val newW = cleaned.toIntOrNull()
                                if (newW != null && newW >= 100) {
                                    val linkedH = (newW * (activeRatioH / activeRatioW)).roundToInt()
                                        .coerceIn(StreamConfig.MIN_STREAM_EDGE, StreamConfig.MAX_STREAM_EDGE)
                                    heightInput = StreamConfig.alignToStep(linkedH, alignStep).toString()
                                }
                            }
                        },
                        label = { Text(stringResource(R.string.custom_width_label)) },
                        singleLine = true,
                        textStyle = MonoTextStyle,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("custom_res_width_input")
                    )
                    IconButton(
                        onClick = {
                            val oldW = widthInput
                            widthInput = heightInput
                            heightInput = oldW
                            val oldRW = ratioWInput
                            ratioWInput = ratioHInput
                            ratioHInput = oldRW
                        },
                        modifier = Modifier.testTag("custom_res_swap_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SwapHoriz,
                            contentDescription = stringResource(R.string.cd_swap_dimensions),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    OutlinedTextField(
                        value = heightInput,
                        onValueChange = { raw ->
                            val cleaned = raw.filter { it.isDigit() }.take(4)
                            heightInput = cleaned
                            if (lockAspectRatio) {
                                val newH = cleaned.toIntOrNull()
                                if (newH != null && newH >= 100) {
                                    val linkedW = (newH * (activeRatioW / activeRatioH)).roundToInt()
                                        .coerceIn(StreamConfig.MIN_STREAM_EDGE, StreamConfig.MAX_STREAM_EDGE)
                                    widthInput = StreamConfig.alignToStep(linkedW, alignStep).toString()
                                }
                            }
                        },
                        label = { Text(stringResource(R.string.custom_height_label)) },
                        singleLine = true,
                        textStyle = MonoTextStyle,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                if (validRes && parsedW != null && parsedH != null) {
                                    onApplyCustomResolution(parsedW, parsedH, alignStep)
                                }
                            }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("custom_res_height_input")
                    )
                }

                // Lock ratio + Scale multipliers
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = lockAspectRatio,
                        onClick = { lockAspectRatio = !lockAspectRatio },
                        leadingIcon = {
                            Icon(
                                imageVector = if (lockAspectRatio) Icons.Filled.Lock else Icons.Filled.LockOpen,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(stringResource(R.string.custom_lock_ratio), maxLines = 1, softWrap = false) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("custom_lock_ratio_chip")
                    )
                    SCALE_FACTORS.forEach { (factor, label) ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                val baseW = parsedW ?: config.width
                                val baseH = parsedH ?: config.height
                                val scaledW = StreamConfig.alignToStep((baseW * factor).roundToInt(), alignStep)
                                val scaledH = StreamConfig.alignToStep((baseH * factor).roundToInt(), alignStep)
                                widthInput = scaledW.toString()
                                heightInput = scaledH.toString()
                                onApplyCustomResolution(scaledW, scaledH, alignStep)
                            },
                            label = { Text(label, style = MonoTextStyle) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("custom_scale_${label}")
                        )
                    }
                }

                // Pixel alignment + Apply resolution row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ALIGNMENT_STEPS.forEach { (step, label) ->
                            FilterChip(
                                selected = alignStep == step,
                                onClick = { alignStep = step },
                                label = { Text(label, style = MonoTextStyle, maxLines = 1, softWrap = false) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("custom_align_${step}px")
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (parsedW != null && parsedH != null) {
                                onApplyCustomResolution(parsedW, parsedH, alignStep)
                            }
                        },
                        enabled = validRes,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("apply_custom_res_button")
                    ) {
                        Text(stringResource(R.string.action_apply))
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // 2. Custom Aspect Ratio Section
                Text(
                    text = stringResource(R.string.custom_ratio_section),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = ratioWInput,
                        onValueChange = { raw ->
                            ratioWInput = raw.filter { it.isDigit() || it == '.' || it == ',' }.take(6)
                        },
                        label = { Text(stringResource(R.string.custom_ratio_w_label)) },
                        singleLine = true,
                        textStyle = MonoTextStyle,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("custom_ratio_w_input")
                    )
                    IconButton(
                        onClick = {
                            val oldRW = ratioWInput
                            ratioWInput = ratioHInput
                            ratioHInput = oldRW
                        },
                        modifier = Modifier.testTag("custom_ratio_swap_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SwapHoriz,
                            contentDescription = stringResource(R.string.cd_swap_ratio),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    OutlinedTextField(
                        value = ratioHInput,
                        onValueChange = { raw ->
                            ratioHInput = raw.filter { it.isDigit() || it == '.' || it == ',' }.take(6)
                        },
                        label = { Text(stringResource(R.string.custom_ratio_h_label)) },
                        singleLine = true,
                        textStyle = MonoTextStyle,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                if (validRatio && parsedRatioW != null && parsedRatioH != null) {
                                    onApplyCustomRatio(parsedRatioW, parsedRatioH, alignStep)
                                }
                            }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("custom_ratio_h_input")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val previewText = if (previewRatioConfig != null) {
                        "${previewRatioConfig.aspectRatioOption.label} → ${previewRatioConfig.width}×${previewRatioConfig.height}"
                    } else {
                        stringResource(R.string.custom_ratio_hint)
                    }
                    Text(
                        text = previewText,
                        style = MonoTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (parsedRatioW != null && parsedRatioH != null) {
                                onApplyCustomRatio(parsedRatioW, parsedRatioH, alignStep)
                            }
                        },
                        enabled = validRatio,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("apply_custom_ratio_button")
                    ) {
                        Text(stringResource(R.string.action_apply))
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }

            // 3. Pipeline & Encoding Controls (structured steppers & segmented bars, easy to set!)
            Text(
                text = stringResource(R.string.custom_pipeline_section),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (supportsVideoTuning) {
                // Video Bitrate Card (matches Frame Rate card: numeric Mbps input + Set)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val parsedBitrate = bitrateInput.trim().replace(',', '.').toFloatOrNull()
                        val validBitrate = bitrateInput.isBlank() || (parsedBitrate != null && parsedBitrate in 0f..64f)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${stringResource(R.string.custom_bitrate_label)} (Mbps)",
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = bitrateInput,
                                onValueChange = { raw ->
                                    bitrateInput = raw.filter { it.isDigit() || it == '.' || it == ',' }.take(4)
                                },
                                placeholder = { Text(stringResource(R.string.custom_bitrate_auto), style = MonoTextStyle) },
                                singleLine = true,
                                textStyle = MonoTextStyle,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Decimal,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        if (validBitrate) {
                                            onSetBitrate(if (bitrateInput.isBlank()) 0f else (parsedBitrate ?: 0f))
                                        }
                                    }
                                ),
                                modifier = Modifier
                                    .width(88.dp)
                                    .testTag("custom_bitrate_input")
                            )
                            OutlinedButton(
                                onClick = {
                                    if (validBitrate) {
                                        onSetBitrate(if (bitrateInput.isBlank()) 0f else (parsedBitrate ?: 0f))
                                    }
                                },
                                enabled = validBitrate,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("apply_custom_bitrate_button")
                            ) {
                                Text(stringResource(R.string.action_set))
                            }
                        }
                    }
                }

                // Video Codec: Full-width segmented row (no horizontal scrolling needed!)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.custom_video_codec_label),
                            style = MaterialTheme.typography.labelLarge
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            VideoCodecType.entries.forEach { codec ->
                                val selected = config.videoCodec == codec
                                val shortName = when (codec) {
                                    VideoCodecType.AUTO -> stringResource(R.string.custom_bitrate_auto)
                                    VideoCodecType.H264 -> "H.264"
                                    VideoCodecType.HEVC -> "H.265"
                                    VideoCodecType.AV1 -> "AV1"
                                }
                                Surface(
                                    onClick = { onSetVideoCodec(codec) },
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                                    shape = MaterialTheme.shapes.small,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("video_codec_chip_${codec.id}")
                                ) {
                                    androidx.compose.foundation.layout.Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    ) {
                                        Text(
                                            text = shortName,
                                            style = MonoTextStyle,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Frame Rate Card
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val parsedFps = fpsInput.toIntOrNull()
                        val validFps = parsedFps != null && parsedFps in 10..240
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.custom_fps_section),
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = fpsInput,
                                onValueChange = { raw -> fpsInput = raw.filter { it.isDigit() }.take(3) },
                                singleLine = true,
                                textStyle = MonoTextStyle,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Number,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = { if (validFps && parsedFps != null) onSetMaxFps(parsedFps) }
                                ),
                                modifier = Modifier
                                    .width(88.dp)
                                    .testTag("custom_fps_input")
                            )
                            OutlinedButton(
                                onClick = { if (validFps && parsedFps != null) onSetMaxFps(parsedFps) },
                                enabled = validFps,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("apply_custom_tuning_button")
                            ) {
                                Text(stringResource(R.string.action_set))
                            }
                        }
                    }
                }
            }

            // Audio Codec (for Dock & Audio modes)
            if (supportsAudioCodec) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.custom_audio_codec_label),
                            style = MaterialTheme.typography.labelLarge
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AudioCodecType.entries.forEach { codec ->
                                val selected = config.audioCodec == codec
                                val shortName = when (codec) {
                                    AudioCodecType.OPUS -> "Opus"
                                    AudioCodecType.AAC -> "AAC"
                                    AudioCodecType.RAW_PCM -> "Raw PCM"
                                }
                                Surface(
                                    onClick = { onSetAudioCodec(codec) },
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                                    shape = MaterialTheme.shapes.small,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("audio_codec_chip_${codec.id}")
                                ) {
                                    androidx.compose.foundation.layout.Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    ) {
                                        Text(
                                            text = shortName,
                                            style = MonoTextStyle,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Custom DPI Card (with steppers & 1-row quick bar)
            if (supportsCustomDpi) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val parsedDpi = dpiInput.toIntOrNull()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.custom_dpi_label),
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Text(
                                    text = if (config.dpi <= 0) stringResource(R.string.custom_dpi_auto) else "${config.dpi} DPI",
                                    style = MonoTextStyle,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val base = if (config.dpi <= 0) 240 else config.dpi
                                        val next = (base - 40).coerceAtLeast(100)
                                        dpiInput = next.toString()
                                        onSetDpi(next)
                                    },
                                    contentPadding = PaddingValues(0.dp),
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("custom_dpi_dec")
                                ) {
                                    Icon(Icons.Filled.Remove, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                OutlinedTextField(
                                    value = dpiInput,
                                    onValueChange = { raw -> dpiInput = raw.filter { it.isDigit() }.take(3) },
                                    placeholder = { Text(stringResource(R.string.custom_dpi_auto), style = MonoTextStyle) },
                                    singleLine = true,
                                    textStyle = MonoTextStyle,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Number,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onDone = {
                                            val nextDpi = if (dpiInput.isBlank()) 0 else (parsedDpi ?: 0).coerceIn(100, 640)
                                            onSetDpi(nextDpi)
                                        }
                                    ),
                                    modifier = Modifier
                                        .width(84.dp)
                                        .testTag("custom_dpi_input")
                                )
                                OutlinedButton(
                                    onClick = {
                                        val base = if (config.dpi <= 0) 200 else config.dpi
                                        val next = (base + 40).coerceAtMost(640)
                                        dpiInput = next.toString()
                                        onSetDpi(next)
                                    },
                                    contentPadding = PaddingValues(0.dp),
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("custom_dpi_inc")
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = config.dpi <= 0,
                                onClick = {
                                    dpiInput = ""
                                    onSetDpi(0)
                                },
                                label = { Text(stringResource(R.string.custom_dpi_auto), style = MonoTextStyle) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("dpi_chip_auto")
                            )
                            OutlinedButton(
                                onClick = {
                                    val nextDpi = if (dpiInput.isBlank()) 0 else (parsedDpi ?: 0).coerceIn(100, 640)
                                    onSetDpi(nextDpi)
                                },
                                enabled = dpiInput.isBlank() || (parsedDpi != null && parsedDpi in 100..640),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("apply_custom_dpi_button")
                            ) {
                                Text(stringResource(R.string.action_set))
                            }
                        }
                    }
                }
            }

            // Mouse / Cursor Mode (Segmented 2-choice selector)
            if (supportsCursor) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.custom_cursor_mode_label),
                            style = MaterialTheme.typography.labelLarge
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CursorMode.entries.forEach { cursor ->
                                val selected = config.cursorMode == cursor
                                Surface(
                                    onClick = { onSetCursorMode(cursor) },
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                                    shape = MaterialTheme.shapes.small,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("cursor_mode_${cursor.id}")
                                ) {
                                    androidx.compose.foundation.layout.Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 6.dp)
                                    ) {
                                        Text(
                                            text = cursor.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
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

            // scrcpy Port Card (quick 27183 default pill + custom numeric input + Set)
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                val parsedPort = portInput.toIntOrNull()
                val validPort = parsedPort != null && parsedPort in 1024..65535
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.custom_scrcpy_port_label),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = config.scrcpyPort == 27183,
                        onClick = {
                            portInput = "27183"
                            onSetScrcpyPort(27183)
                        },
                        label = { Text("27183", style = MonoTextStyle) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("custom_scrcpy_port_default")
                    )
                    OutlinedTextField(
                        value = portInput,
                        onValueChange = { raw -> portInput = raw.filter { it.isDigit() }.take(5) },
                        singleLine = true,
                        textStyle = MonoTextStyle,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { if (validPort && parsedPort != null) onSetScrcpyPort(parsedPort) }
                        ),
                        modifier = Modifier
                            .width(92.dp)
                            .testTag("custom_scrcpy_port_input")
                    )
                    OutlinedButton(
                        onClick = { if (validPort && parsedPort != null) onSetScrcpyPort(parsedPort) },
                        enabled = validPort,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("apply_custom_port_button")
                    ) {
                        Text(stringResource(R.string.action_set))
                    }
                }
            }
        }
    }
}
