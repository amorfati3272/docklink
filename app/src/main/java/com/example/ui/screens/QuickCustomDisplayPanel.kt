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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import com.example.ui.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Refresh
import com.example.ui.icons.filled.SwapHoriz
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
import com.example.core.moonlight.MoonlightAudioChannels
import com.example.core.moonlight.MoonlightAudioLatency
import com.example.core.moonlight.MoonlightFramePacingMode
import com.example.core.moonlight.MoonlightTouchMode
import com.example.core.moonlight.MoonlightVPlusConfig
import com.example.ui.theme.MonoTextStyle
import java.util.Locale
import kotlin.math.roundToInt

private val ALIGNMENT_STEPS = listOf(2 to "2px", 8 to "8px", 16 to "16px")
private val SCALE_FACTORS = listOf(0.5f to "0.5×", 0.75f to "0.75×", 1.25f to "1.25×", 1.5f to "1.5×", 2f to "2×")
private val DPI_PRESETS = listOf(0, 160, 200, 240, 320, 400)
private val QUICK_RATIOS = listOf(
    16f to 9f,
    16f to 10f,
    21f to 9f,
    4f to 3f,
    3f to 2f,
    1f to 1f
)

private enum class CustomDisplayTab { SIZE, TUNING }

/**
 * Compact, chip-first tabbed inline tuning sheet for custom display geometry & pipeline tuning.
 * Keeps every control compact (~280dp tall) instead of dumping a long vertical wall of fields.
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
    onApplyTargetDeviceResolution: ((width: Int, height: Int, dpi: Int?) -> Unit)? = null,
    onResetTargetDeviceResolution: (() -> Unit)? = null,
    onResetToStandard: () -> Unit,
    onClose: () -> Unit,
    onUpdateConfig: (((StreamConfig) -> StreamConfig) -> Unit)? = null,
    moonlightVPlusConfig: MoonlightVPlusConfig? = null,
    onUpdateMoonlightVPlusConfig: (((MoonlightVPlusConfig) -> MoonlightVPlusConfig) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val supportsCustomGeometry = config.mode != RemoteMode.MIC_AUDIO
    val supportsCustomDpi = !config.mode.isPcRemote &&
        config.mode != RemoteMode.MIC_AUDIO &&
        config.mode != RemoteMode.REMOTE_CAM
    val supportsTargetPhysicalResize = !config.mode.isPcRemote &&
        config.mode != RemoteMode.VIRTUAL_DISPLAY &&
        config.mode != RemoteMode.MIC_AUDIO &&
        config.mode != RemoteMode.REMOTE_CAM &&
        onApplyTargetDeviceResolution != null
    val supportsVideoTuning = config.mode != RemoteMode.MIC_AUDIO
    val supportsAudioCodec = config.mode == RemoteMode.VIRTUAL_DISPLAY || config.mode == RemoteMode.MIC_AUDIO
    val supportsScrcpyPort = !config.mode.isPcRemote
    val supportsCursor = config.mode == RemoteMode.VIRTUAL_DISPLAY ||
        config.mode == RemoteMode.MIRROR ||
        config.mode == RemoteMode.GAME_MODE

    var activeTab by remember(supportsCustomGeometry) {
        mutableStateOf(if (supportsCustomGeometry) CustomDisplayTab.SIZE else CustomDisplayTab.TUNING)
    }

    var widthInput by remember { mutableStateOf(config.width.toString()) }
    var heightInput by remember { mutableStateOf(config.height.toString()) }
    var ratioWInput by remember { mutableStateOf(config.aspectRatioOption.widthRatio.toString()) }
    var ratioHInput by remember { mutableStateOf(config.aspectRatioOption.heightRatio.toString()) }
    var dpiInput by remember { mutableStateOf(if (config.dpi > 0) config.dpi.toString() else "") }
    var showCustomDpiField by remember { mutableStateOf(false) }
    var fpsInput by remember { mutableStateOf(if (config.maxFps <= 0) "" else config.maxFps.toString()) }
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
        fpsInput = if (config.maxFps <= 0) "" else config.maxFps.toString()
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
    val alignedPreviewW = parsedW?.let { StreamConfig.alignToStep(it, alignStep) } ?: config.width
    val alignedPreviewH = parsedH?.let { StreamConfig.alignToStep(it, alignStep) } ?: config.height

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

    val megapixelsText = remember(alignedPreviewW, alignedPreviewH) {
        String.format(Locale.US, "%.2f MP", (alignedPreviewW.toLong() * alignedPreviewH.toLong()) / 1_000_000f)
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
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Compact Top Row: Tab chips (Size / Ratio / Tuning) + Reset & Close icon buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (supportsCustomGeometry) {
                        FilterChip(
                            selected = activeTab == CustomDisplayTab.SIZE,
                            onClick = { activeTab = CustomDisplayTab.SIZE },
                            label = { Text(stringResource(R.string.custom_display_tab_size), style = MaterialTheme.typography.labelMedium) },
                            modifier = Modifier.testTag("custom_display_tab_size")
                        )
                    }
                    FilterChip(
                        selected = activeTab == CustomDisplayTab.TUNING,
                        onClick = { activeTab = CustomDisplayTab.TUNING },
                        label = { Text(stringResource(R.string.custom_display_tab_tuning), style = MaterialTheme.typography.labelMedium) },
                        modifier = Modifier.testTag("custom_display_tab_tuning")
                    )
                }

                IconButton(
                    onClick = {
                        onResetToStandard()
                        alignStep = 8
                        lockAspectRatio = false
                    },
                    modifier = Modifier.testTag("custom_display_reset_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = stringResource(R.string.action_reset),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("close_custom_display_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.cd_close_custom_display),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (supportsCustomGeometry && activeTab != CustomDisplayTab.TUNING) {
                val summaryRatio = AspectRatioOption.fromDimensions(alignedPreviewW, alignedPreviewH).label
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${alignedPreviewW}×${alignedPreviewH} • $summaryRatio",
                        style = MonoTextStyle,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = megapixelsText,
                        style = MonoTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            when (activeTab) {
                CustomDisplayTab.SIZE -> {
                    // Compact W x H + Swap + Apply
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
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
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
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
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

                    // Scale + Lock + Alignment + Apply in two ultra-clean chip rows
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
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            label = { Text(stringResource(R.string.custom_lock_ratio), maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("custom_lock_ratio_chip")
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
                                modifier = Modifier.testTag("custom_scale_$label")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        QUICK_RATIOS.forEach { (rw, rh) ->
                            val label = "${rw.roundToInt()}:${rh.roundToInt()}"
                            val isSelected = config.aspectRatioOption.label == label
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    ratioWInput = rw.roundToInt().toString()
                                    ratioHInput = rh.roundToInt().toString()
                                    onApplyCustomRatio(rw, rh, alignStep)
                                },
                                label = { Text(label, style = MonoTextStyle) },
                                modifier = Modifier.testTag("custom_quick_ratio_$label")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                                    label = { Text(label, style = MonoTextStyle) },
                                    modifier = Modifier.testTag("custom_align_${step}px")
                                )
                            }
                        }
                        Button(
                            onClick = {
                                if (parsedW != null && parsedH != null) {
                                    onApplyCustomResolution(parsedW, parsedH, alignStep)
                                }
                            },
                            enabled = validRes,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("apply_custom_res_button")
                        ) {
                            Text(stringResource(R.string.action_apply), maxLines = 1, softWrap = false)
                        }
                    }

                    if (supportsTargetPhysicalResize) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val w = parsedW ?: config.width
                                    val h = parsedH ?: config.height
                                    val alignedW = StreamConfig.alignToStep(w, alignStep)
                                    val alignedH = StreamConfig.alignToStep(h, alignStep)
                                    onApplyCustomResolution(alignedW, alignedH, alignStep)
                                    onApplyTargetDeviceResolution?.invoke(
                                        alignedW,
                                        alignedH,
                                        config.dpi.takeIf { it in 100..640 }
                                    )
                                },
                                enabled = validRes,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("apply_target_wm_size_button")
                            ) {
                                Text("Set Target Display (${alignedPreviewW}×${alignedPreviewH})", maxLines = 1, softWrap = false)
                            }
                            if (onResetTargetDeviceResolution != null) {
                                OutlinedButton(
                                    onClick = onResetTargetDeviceResolution,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("reset_target_wm_size_button")
                                ) {
                                    Text("Reset Native", maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }

                    // Compact chip-based DPI row right inside Size tab
                    if (supportsCustomDpi) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.custom_dpi_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            DPI_PRESETS.forEach { presetDpi ->
                                val selected = if (presetDpi == 0) config.dpi <= 0 else config.dpi == presetDpi
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        dpiInput = if (presetDpi == 0) "" else presetDpi.toString()
                                        showCustomDpiField = false
                                        onSetDpi(presetDpi)
                                    },
                                    label = {
                                        Text(
                                            text = if (presetDpi == 0) stringResource(R.string.custom_dpi_auto) else "$presetDpi",
                                            style = MonoTextStyle
                                        )
                                    },
                                    modifier = Modifier.testTag(if (presetDpi == 0) "dpi_chip_auto" else "dpi_chip_$presetDpi")
                                )
                            }
                            val isNonPresetDpi = config.dpi > 0 && config.dpi !in DPI_PRESETS
                            FilterChip(
                                selected = showCustomDpiField || isNonPresetDpi,
                                onClick = { showCustomDpiField = !showCustomDpiField },
                                label = {
                                    Text(
                                        text = if (isNonPresetDpi) "${config.dpi}" else stringResource(R.string.custom_res_chip),
                                        style = MonoTextStyle
                                    )
                                },
                                modifier = Modifier.testTag("dpi_chip_custom")
                            )
                        }

                        if (showCustomDpiField) {
                            val parsedDpi = dpiInput.toIntOrNull()
                            val validDpi = dpiInput.isBlank() || (parsedDpi != null && parsedDpi in 100..640)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = dpiInput,
                                    onValueChange = { raw -> dpiInput = raw.filter { it.isDigit() }.take(3) },
                                    label = { Text("DPI (100–640)") },
                                    singleLine = true,
                                    textStyle = MonoTextStyle,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(
                                        onDone = {
                                            if (validDpi) {
                                                onSetDpi(if (dpiInput.isBlank()) 0 else (parsedDpi ?: 0))
                                                showCustomDpiField = false
                                            }
                                        }
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("custom_dpi_input")
                                )
                                OutlinedButton(
                                    onClick = {
                                        if (validDpi) {
                                            onSetDpi(if (dpiInput.isBlank()) 0 else (parsedDpi ?: 0))
                                            showCustomDpiField = false
                                        }
                                    },
                                    enabled = validDpi,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("apply_custom_dpi_button")
                                ) {
                                    Text(stringResource(R.string.action_set), maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                }

                CustomDisplayTab.TUNING -> {
                    val isMoonlight = config.mode == RemoteMode.MOONLIGHT &&
                        moonlightVPlusConfig != null &&
                        onUpdateMoonlightVPlusConfig != null

                    // One-tap tuning presets (wired to real StreamConfig & MoonlightVPlusConfig fields)
                    if (supportsVideoTuning) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.pipeline_preset_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val presets = listOf(
                                Triple("low_lat", 60, 12f),
                                Triple("balanced", 60, 20f),
                                Triple("sharp_text", 60, 40f),
                                Triple("battery", 30, 8f)
                            )
                            presets.forEach { (presetId, fps, mbps) ->
                                val label = when (presetId) {
                                    "low_lat" -> stringResource(R.string.pipeline_preset_low_lat)
                                    "sharp_text" -> stringResource(R.string.pipeline_preset_sharp_text)
                                    "battery" -> stringResource(R.string.pipeline_preset_battery)
                                    else -> stringResource(R.string.pipeline_preset_balanced)
                                }
                                val selected = config.maxFps == fps && config.bitrateMbps == mbps
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        onSetMaxFps(fps)
                                        onSetBitrate(mbps)
                                        if (presetId == "low_lat" || presetId == "battery") {
                                            onUpdateConfig?.invoke { it.copy(lowLatencyDecoder = true) }
                                        }
                                        if (isMoonlight) {
                                            onUpdateMoonlightVPlusConfig?.invoke { cfg ->
                                                when (presetId) {
                                                    "low_lat" -> cfg.copy(
                                                        framePacing = MoonlightFramePacingMode.ULTRA_LOW_LATENCY,
                                                        chroma444 = false,
                                                        lowLatencyDecode = true,
                                                        adaptiveBitrate = true
                                                    )
                                                    "sharp_text" -> cfg.copy(
                                                        framePacing = MoonlightFramePacingMode.BALANCED,
                                                        chroma444 = true,
                                                        fullColorRange = true
                                                    )
                                                    "battery" -> cfg.copy(
                                                        framePacing = MoonlightFramePacingMode.SMOOTHEST,
                                                        chroma444 = false,
                                                        hdrEnabled = false,
                                                        adaptiveBitrate = true
                                                    )
                                                    else -> cfg.copy(
                                                        framePacing = MoonlightFramePacingMode.BALANCED,
                                                        chroma444 = false,
                                                        lowLatencyDecode = true,
                                                        adaptiveBitrate = true
                                                    )
                                                }
                                            }
                                        }
                                    },
                                    label = { Text(label, maxLines = 1, softWrap = false) },
                                    modifier = Modifier.testTag("tuning_preset_$presetId")
                                )
                            }
                        }
                    }

                    // Video & encoder tuning row
                    if (isMoonlight && moonlightVPlusConfig != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.pipeline_video_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FilterChip(
                                selected = moonlightVPlusConfig.hdrEnabled,
                                onClick = { onUpdateMoonlightVPlusConfig?.invoke { it.copy(hdrEnabled = !it.hdrEnabled) } },
                                label = { Text("HDR", style = MonoTextStyle, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("tuning_ml_hdr")
                            )
                            FilterChip(
                                selected = moonlightVPlusConfig.chroma444,
                                onClick = { onUpdateMoonlightVPlusConfig?.invoke { it.copy(chroma444 = !it.chroma444) } },
                                label = { Text("4:4:4", style = MonoTextStyle, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("tuning_ml_chroma444")
                            )
                            FilterChip(
                                selected = moonlightVPlusConfig.fullColorRange,
                                onClick = { onUpdateMoonlightVPlusConfig?.invoke { it.copy(fullColorRange = !it.fullColorRange) } },
                                label = { Text(stringResource(R.string.pipeline_full_range), maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("tuning_ml_full_range")
                            )
                            FilterChip(
                                selected = moonlightVPlusConfig.lowLatencyDecode,
                                onClick = { onUpdateMoonlightVPlusConfig?.invoke { it.copy(lowLatencyDecode = !it.lowLatencyDecode) } },
                                label = { Text(stringResource(R.string.pipeline_low_lat_dec), maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("tuning_ml_lowlat_dec")
                            )
                            FilterChip(
                                selected = moonlightVPlusConfig.adaptiveBitrate,
                                onClick = { onUpdateMoonlightVPlusConfig?.invoke { it.copy(adaptiveBitrate = !it.adaptiveBitrate) } },
                                label = { Text("ABR", style = MonoTextStyle, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("tuning_ml_abr")
                            )
                        }

                        // Frame pacing row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.pipeline_pacing_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            MoonlightFramePacingMode.entries.forEach { pacing ->
                                val shortLabel = when (pacing) {
                                    MoonlightFramePacingMode.ULTRA_LOW_LATENCY -> stringResource(R.string.pipeline_pacing_low)
                                    MoonlightFramePacingMode.BALANCED -> stringResource(R.string.pipeline_pacing_balanced)
                                    MoonlightFramePacingMode.SMOOTHEST -> stringResource(R.string.pipeline_pacing_smooth)
                                }
                                FilterChip(
                                    selected = moonlightVPlusConfig.framePacing == pacing,
                                    onClick = { onUpdateMoonlightVPlusConfig?.invoke { it.copy(framePacing = pacing) } },
                                    label = { Text(shortLabel, maxLines = 1, softWrap = false) },
                                    modifier = Modifier.testTag("tuning_ml_pacing_${pacing.id}")
                                )
                            }
                        }

                        // Audio row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.pipeline_audio_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            MoonlightAudioChannels.entries.forEach { ch ->
                                FilterChip(
                                    selected = moonlightVPlusConfig.audioChannels == ch,
                                    onClick = { onUpdateMoonlightVPlusConfig?.invoke { it.copy(audioChannels = ch) } },
                                    label = { Text(ch.label, style = MonoTextStyle, maxLines = 1, softWrap = false) },
                                    modifier = Modifier.testTag("tuning_ml_ch_${ch.id}")
                                )
                            }
                            MoonlightAudioLatency.entries.forEach { lat ->
                                val latLabel = when (lat) {
                                    MoonlightAudioLatency.LOW -> stringResource(R.string.pipeline_audio_buf_low)
                                    MoonlightAudioLatency.BALANCED -> stringResource(R.string.pipeline_audio_buf_bal)
                                    MoonlightAudioLatency.SAFE -> stringResource(R.string.pipeline_audio_buf_safe)
                                }
                                FilterChip(
                                    selected = moonlightVPlusConfig.audioLatency == lat,
                                    onClick = { onUpdateMoonlightVPlusConfig?.invoke { it.copy(audioLatency = lat) } },
                                    label = { Text(latLabel, maxLines = 1, softWrap = false) },
                                    modifier = Modifier.testTag("tuning_ml_aud_lat_${lat.id}")
                                )
                            }
                            FilterChip(
                                selected = moonlightVPlusConfig.muteClientAudio,
                                onClick = { onUpdateMoonlightVPlusConfig?.invoke { it.copy(muteClientAudio = !it.muteClientAudio) } },
                                label = { Text(stringResource(R.string.pipeline_mute_phone), maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("tuning_ml_mute_client")
                            )
                            FilterChip(
                                selected = moonlightVPlusConfig.playAudioOnHost,
                                onClick = { onUpdateMoonlightVPlusConfig?.invoke { it.copy(playAudioOnHost = !it.playAudioOnHost) } },
                                label = { Text(stringResource(R.string.moonlight_feat_host_audio), maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("tuning_ml_host_audio")
                            )
                        }

                        // Input & sync row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.pipeline_input_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            MoonlightTouchMode.entries.forEach { mode ->
                                val modeLabel = when (mode) {
                                    MoonlightTouchMode.NATIVE_MULTITOUCH -> stringResource(R.string.pipeline_touch_multitouch)
                                    MoonlightTouchMode.TRACKPAD -> stringResource(R.string.pipeline_touch_trackpad)
                                    MoonlightTouchMode.DIRECT_MOUSE -> stringResource(R.string.pipeline_touch_mouse)
                                }
                                FilterChip(
                                    selected = moonlightVPlusConfig.touchMode == mode,
                                    onClick = { onUpdateMoonlightVPlusConfig?.invoke { it.copy(touchMode = mode) } },
                                    label = { Text(modeLabel, maxLines = 1, softWrap = false) },
                                    modifier = Modifier.testTag("tuning_ml_touch_${mode.id}")
                                )
                            }
                            FilterChip(
                                selected = moonlightVPlusConfig.clipboardSync,
                                onClick = { onUpdateMoonlightVPlusConfig?.invoke { it.copy(clipboardSync = !it.clipboardSync) } },
                                label = { Text("Clipboard", maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("tuning_ml_clipboard")
                            )
                            FilterChip(
                                selected = moonlightVPlusConfig.rumbleEnabled,
                                onClick = { onUpdateMoonlightVPlusConfig?.invoke { it.copy(rumbleEnabled = !it.rumbleEnabled) } },
                                label = { Text("Rumble", maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("tuning_ml_rumble")
                            )
                        }
                    } else if (!config.mode.isPcRemote && onUpdateConfig != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Device",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FilterChip(
                                selected = config.lowLatencyDecoder,
                                onClick = { onUpdateConfig { it.copy(lowLatencyDecoder = !it.lowLatencyDecoder) } },
                                label = { Text("Low-Lat Dec", maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("tuning_scrcpy_lowlat_dec")
                            )
                            FilterChip(
                                selected = config.turnScreenOff,
                                onClick = { onUpdateConfig { it.copy(turnScreenOff = !it.turnScreenOff) } },
                                label = { Text("Screen Off", maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("tuning_scrcpy_screen_off")
                            )
                            FilterChip(
                                selected = config.stayAwake,
                                onClick = { onUpdateConfig { it.copy(stayAwake = !it.stayAwake) } },
                                label = { Text("Stay Awake", maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("tuning_scrcpy_stay_awake")
                            )
                        }
                    }

                    if (supportsAudioCodec) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.custom_audio_codec_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            AudioCodecType.entries.forEach { codec ->
                                val shortName = when (codec) {
                                    AudioCodecType.OPUS -> "Opus"
                                    AudioCodecType.AAC -> "AAC"
                                    AudioCodecType.RAW_PCM -> "Raw PCM"
                                }
                                FilterChip(
                                    selected = config.audioCodec == codec,
                                    onClick = { onSetAudioCodec(codec) },
                                    label = { Text(shortName, style = MonoTextStyle) },
                                    modifier = Modifier.testTag("audio_codec_chip_${codec.id}")
                                )
                            }
                        }
                    }

                    if (supportsCursor) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.custom_cursor_mode_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            CursorMode.entries.forEach { cursor ->
                                FilterChip(
                                    selected = config.cursorMode == cursor,
                                    onClick = { onSetCursorMode(cursor) },
                                    label = { Text(cursor.label, maxLines = 1, softWrap = false) },
                                    modifier = Modifier.testTag("cursor_mode_${cursor.id}")
                                )
                            }
                        }
                    }

                    // Compact custom numeric overrides on one tidy row (FPS, Mbps, Port)
                    val parsedFps = fpsInput.trim().toIntOrNull()
                    val validFps = fpsInput.isBlank() || (parsedFps != null && (parsedFps == 0 || parsedFps in 10..240))
                    val parsedBitrate = bitrateInput.trim().replace(',', '.').toFloatOrNull()
                    val maxBitrateMbps = if (config.mode == RemoteMode.MOONLIGHT) 150f else 64f
                    val validBitrate = bitrateInput.isBlank() || (parsedBitrate != null && parsedBitrate in 0f..maxBitrateMbps)
                    val parsedPort = portInput.toIntOrNull()
                    val validPort = !supportsScrcpyPort || (parsedPort != null && parsedPort in 1024..65535)
                    val allTuningValid = (!supportsVideoTuning || (validFps && validBitrate)) && validPort

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (supportsVideoTuning) {
                            OutlinedTextField(
                                value = fpsInput,
                                onValueChange = { raw -> fpsInput = raw.filter { it.isDigit() }.take(3) },
                                label = { Text("FPS") },
                                placeholder = { Text(stringResource(R.string.label_auto), style = MonoTextStyle) },
                                singleLine = true,
                                textStyle = MonoTextStyle,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("custom_fps_input")
                            )
                            OutlinedTextField(
                                value = bitrateInput,
                                onValueChange = { raw ->
                                    bitrateInput = raw.filter { it.isDigit() || it == '.' || it == ',' }.take(5)
                                },
                                label = { Text("Mbps") },
                                placeholder = { Text(stringResource(R.string.label_auto), style = MonoTextStyle) },
                                singleLine = true,
                                textStyle = MonoTextStyle,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = if (supportsScrcpyPort) ImeAction.Next else ImeAction.Done),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("custom_bitrate_input")
                            )
                        }
                        if (supportsScrcpyPort) {
                            OutlinedTextField(
                                value = portInput,
                                onValueChange = { raw -> portInput = raw.filter { it.isDigit() }.take(5) },
                                label = { Text("Port") },
                                singleLine = true,
                                textStyle = MonoTextStyle,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        if (allTuningValid) {
                                            if (supportsVideoTuning) {
                                                onSetMaxFps(if (fpsInput.isBlank()) 0 else (parsedFps ?: 0))
                                                onSetBitrate(if (bitrateInput.isBlank()) 0f else (parsedBitrate ?: 0f))
                                            }
                                            if (parsedPort != null) onSetScrcpyPort(parsedPort)
                                        }
                                    }
                                ),
                                modifier = Modifier
                                    .weight(1.1f)
                                    .testTag("custom_scrcpy_port_input")
                            )
                        }
                        Button(
                            onClick = {
                                if (allTuningValid) {
                                    if (supportsVideoTuning) {
                                        onSetMaxFps(if (fpsInput.isBlank()) 0 else (parsedFps ?: 0))
                                        onSetBitrate(if (bitrateInput.isBlank()) 0f else (parsedBitrate ?: 0f))
                                    }
                                    if (supportsScrcpyPort && parsedPort != null) onSetScrcpyPort(parsedPort)
                                }
                            },
                            enabled = allTuningValid,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("apply_custom_tuning_button")
                        ) {
                            Text(stringResource(R.string.action_set), maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }
}
