package com.example.ui.screens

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
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.model.AspectRatioOption
import com.example.core.model.RemoteMode
import com.example.core.model.StreamConfig
import com.example.ui.theme.MeshEmerald
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalCyan
import java.util.Locale
import kotlin.math.roundToInt

private data class QuickResPreset(val label: String, val width: Int, val height: Int)

private val QUICK_CUSTOM_RES_PRESETS = listOf(
    QuickResPreset("1280×720", 1280, 720),
    QuickResPreset("1280×800", 1280, 800),
    QuickResPreset("1600×900", 1600, 900),
    QuickResPreset("1920×1080", 1920, 1080),
    QuickResPreset("1920×1200", 1920, 1200),
    QuickResPreset("2400×1080", 2400, 1080),
    QuickResPreset("2560×1080", 2560, 1080),
    QuickResPreset("2560×1440", 2560, 1440),
    QuickResPreset("2560×1600", 2560, 1600),
    QuickResPreset("3440×1440", 3440, 1440),
    QuickResPreset("3840×2160", 3840, 2160)
)

private val ALIGNMENT_STEPS = listOf(2 to "2px Even", 8 to "8px Block", 16 to "16px Align")
private val SCALE_FACTORS = listOf(0.5f to "0.5×", 0.75f to "0.75×", 1.25f to "1.25×", 1.5f to "1.5×", 2f to "2×")
private val CUSTOM_FPS_OPTIONS = listOf(24, 30, 48, 60, 90, 120, 144)

/**
 * Merged Custom Resolution & Aspect Ratio panel with pixel alignment, aspect-lock scaling,
 * quick scale multipliers, custom DPI, custom FPS, orientation swap, live MP summary,
 * and one-tap reset.
 */
@Composable
fun QuickCustomDisplayPanel(
    config: StreamConfig,
    onApplyCustomResolution: (width: Int, height: Int, alignStep: Int) -> Unit,
    onApplyCustomRatio: (widthPart: Float, heightPart: Float, alignStep: Int) -> Unit,
    onApplyPresetRatio: (AspectRatioOption) -> Unit,
    onSetDpi: (Int) -> Unit,
    onSetMaxFps: (Int) -> Unit,
    onResetToStandard: () -> Unit,
    onClose: () -> Unit,
    lastCustomWidth: Int = 0,
    lastCustomHeight: Int = 0,
    lastCustomRatioW: Float = 0f,
    lastCustomRatioH: Float = 0f,
    modifier: Modifier = Modifier
) {
    var widthInput by remember { mutableStateOf(config.width.toString()) }
    var heightInput by remember { mutableStateOf(config.height.toString()) }
    var ratioWInput by remember { mutableStateOf(config.aspectRatioOption.widthRatio.toString()) }
    var ratioHInput by remember { mutableStateOf(config.aspectRatioOption.heightRatio.toString()) }
    var dpiInput by remember { mutableStateOf(if (config.dpi > 0) config.dpi.toString() else "") }
    var fpsInput by remember { mutableStateOf(config.maxFps.toString()) }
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

    val supportsCustomDpi = config.mode == RemoteMode.VIRTUAL_DISPLAY || config.mode == RemoteMode.GAME_MODE
    val megapixelsText = remember(alignedPreviewW, alignedPreviewH, config.width, config.height) {
        val w = alignedPreviewW ?: config.width
        val h = alignedPreviewH ?: config.height
        String.format(Locale.US, "%.2f MP", (w.toLong() * h.toLong()) / 1_000_000f)
    }

    Surface(
        color = ObsidianBg,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, SignalCyan.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("quick_custom_display_panel")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Merged Header + Reset + Close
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
                        imageVector = Icons.Filled.AspectRatio,
                        contentDescription = null,
                        tint = SignalCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.custom_display_merged_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = SignalCyan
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

            // Live Summary Readout
            Surface(
                color = SignalCyan.copy(alpha = 0.08f),
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, SignalCyan.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                val summaryW = alignedPreviewW ?: config.width
                val summaryH = alignedPreviewH ?: config.height
                val summaryRatio = AspectRatioOption.fromDimensions(summaryW, summaryH).label
                val orientLabel = if (summaryW >= summaryH) "Landscape" else "Portrait"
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
                        color = SignalCyan,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "$megapixelsText • $orientLabel",
                        style = MonoTextStyle,
                        color = MeshEmerald
                    )
                }
            }

            // 1. Custom Resolution Section
            Text(
                text = "Resolution (px)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (lastCustomWidth >= StreamConfig.MIN_STREAM_EDGE && lastCustomHeight >= StreamConfig.MIN_STREAM_EDGE) {
                    FilterChip(
                        selected = config.isCustomResolution &&
                            config.width == lastCustomWidth &&
                            config.height == lastCustomHeight,
                        onClick = {
                            widthInput = lastCustomWidth.toString()
                            heightInput = lastCustomHeight.toString()
                            onApplyCustomResolution(lastCustomWidth, lastCustomHeight, alignStep)
                        },
                        label = { Text("Last: ${lastCustomWidth}×${lastCustomHeight}", style = MonoTextStyle) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("quick_res_last_custom")
                    )
                }
                QUICK_CUSTOM_RES_PRESETS.forEach { preset ->
                    FilterChip(
                        selected = config.isCustomResolution &&
                            config.width == preset.width &&
                            config.height == preset.height,
                        onClick = {
                            widthInput = preset.width.toString()
                            heightInput = preset.height.toString()
                            onApplyCustomResolution(preset.width, preset.height, alignStep)
                        },
                        label = { Text(preset.label, style = MonoTextStyle) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("quick_res_${preset.width}x${preset.height}")
                    )
                }
            }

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

            // Lock ratio + Scale multipliers + Apply Res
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
                    label = { Text("Lock Ratio", maxLines = 1, softWrap = false) },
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

            // 2. Merged Aspect Ratio Section
            Text(
                text = "Aspect Ratio (W : H)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (lastCustomRatioW > 0f && lastCustomRatioH > 0f) {
                    val savedOpt = remember(lastCustomRatioW, lastCustomRatioH) {
                        AspectRatioOption.custom(lastCustomRatioW, lastCustomRatioH)
                    }
                    FilterChip(
                        selected = config.aspectRatioOption.id == savedOpt.id,
                        onClick = {
                            ratioWInput = savedOpt.widthRatio.toString()
                            ratioHInput = savedOpt.heightRatio.toString()
                            onApplyCustomRatio(lastCustomRatioW, lastCustomRatioH, alignStep)
                        },
                        label = { Text("Last: ${savedOpt.label}", style = MonoTextStyle) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("quick_ratio_last_custom")
                    )
                }
                AspectRatioOption.QUICK_CUSTOM_RATIOS.forEach { preset ->
                    FilterChip(
                        selected = config.aspectRatioOption.id == preset.id,
                        onClick = {
                            ratioWInput = preset.widthRatio.toString()
                            ratioHInput = preset.heightRatio.toString()
                            onApplyPresetRatio(preset)
                        },
                        label = { Text(preset.label, style = MonoTextStyle) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("quick_ratio_${preset.id}")
                    )
                }
            }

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
                        tint = SignalCyan,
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
                    "e.g. 16:10, 19.5:9, 2.39:1"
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

            // 3. Extra Custom Display Settings (Custom FPS + Custom DPI)
            Text(
                text = if (supportsCustomDpi) "Custom FPS & DPI" else "Custom Frame Rate (FPS)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CUSTOM_FPS_OPTIONS.forEach { fps ->
                    FilterChip(
                        selected = config.maxFps == fps,
                        onClick = {
                            fpsInput = fps.toString()
                            onSetMaxFps(fps)
                        },
                        label = { Text("${fps}fps", style = MonoTextStyle) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("custom_fps_chip_$fps")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val parsedFps = fpsInput.toIntOrNull()
                val validFps = parsedFps != null && parsedFps in 10..240
                OutlinedTextField(
                    value = fpsInput,
                    onValueChange = { raw -> fpsInput = raw.filter { it.isDigit() }.take(3) },
                    label = { Text("FPS (10–240)") },
                    singleLine = true,
                    textStyle = MonoTextStyle,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (validFps && parsedFps != null) onSetMaxFps(parsedFps)
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("custom_fps_input")
                )
                if (supportsCustomDpi) {
                    val parsedDpi = dpiInput.toIntOrNull()
                    OutlinedTextField(
                        value = dpiInput,
                        onValueChange = { raw -> dpiInput = raw.filter { it.isDigit() }.take(3) },
                        label = { Text("DPI (Auto if blank)") },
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
                            .weight(1f)
                            .testTag("custom_dpi_input")
                    )
                }
                Button(
                    onClick = {
                        if (validFps && parsedFps != null) onSetMaxFps(parsedFps)
                        if (supportsCustomDpi) {
                            val parsedDpi = dpiInput.toIntOrNull()
                            val nextDpi = if (dpiInput.isBlank()) 0 else (parsedDpi ?: 0).coerceIn(100, 640)
                            onSetDpi(nextDpi)
                        }
                    },
                    enabled = validFps,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("apply_custom_tuning_button")
                ) {
                    Text("Set")
                }
            }
            if (supportsCustomDpi) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(0 to "Auto DPI", 160 to "160", 200 to "200", 240 to "240", 320 to "320", 420 to "420", 480 to "480").forEach { (dpi, label) ->
                        FilterChip(
                            selected = if (dpi == 0) config.dpi <= 0 else config.dpi == dpi,
                            onClick = {
                                dpiInput = if (dpi == 0) "" else dpi.toString()
                                onSetDpi(dpi)
                            },
                            label = { Text(label, style = MonoTextStyle) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("custom_dpi_chip_$dpi")
                        )
                    }
                }
            }
        }
    }
}
