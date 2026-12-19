package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.model.AspectRatioOption
import com.example.core.model.StreamConfig
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalCyan

enum class CustomDisplayTab {
    RESOLUTION,
    RATIO
}

private data class QuickResPreset(val label: String, val width: Int, val height: Int)

private val QUICK_CUSTOM_RES_PRESETS = listOf(
    QuickResPreset("1280×800", 1280, 800),
    QuickResPreset("1600×900", 1600, 900),
    QuickResPreset("1920×1200", 1920, 1200),
    QuickResPreset("2400×1080", 2400, 1080),
    QuickResPreset("2560×1080", 2560, 1080),
    QuickResPreset("2560×1600", 2560, 1600),
    QuickResPreset("3440×1440", 3440, 1440)
)

@Composable
fun QuickCustomDisplayPanel(
    config: StreamConfig,
    activeTab: CustomDisplayTab,
    onSelectTab: (CustomDisplayTab) -> Unit,
    onApplyCustomResolution: (Int, Int) -> Unit,
    onApplyCustomRatio: (Float, Float) -> Unit,
    onApplyPresetRatio: (AspectRatioOption) -> Unit,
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

    LaunchedEffect(config.width, config.height) {
        widthInput = config.width.toString()
        heightInput = config.height.toString()
    }
    LaunchedEffect(config.aspectRatioOption.id) {
        ratioWInput = config.aspectRatioOption.widthRatio.toString()
        ratioHInput = config.aspectRatioOption.heightRatio.toString()
    }

    val parsedW = widthInput.trim().toIntOrNull()
    val parsedH = heightInput.trim().toIntOrNull()
    val validRes = parsedW != null && parsedH != null && parsedW >= 200 && parsedH >= 200
    val alignedPreviewW = parsedW?.let { StreamConfig.alignToEven(it) }
    val alignedPreviewH = parsedH?.let { StreamConfig.alignToEven(it) }

    val parsedRatioW = ratioWInput.trim().replace(',', '.').toFloatOrNull()
    val parsedRatioH = ratioHInput.trim().replace(',', '.').toFloatOrNull()
    val validRatio = parsedRatioW != null && parsedRatioH != null && parsedRatioW > 0f && parsedRatioH > 0f
    val previewRatioConfig = remember(config.resolutionTier, config.orientation, parsedRatioW, parsedRatioH) {
        if (validRatio && parsedRatioW != null && parsedRatioH != null) {
            config.withCustomAspectRatio(parsedRatioW, parsedRatioH)
        } else {
            null
        }
    }

    Surface(
        color = ObsidianBg,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, SignalCyan.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("quick_custom_display_panel")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = activeTab == CustomDisplayTab.RESOLUTION,
                        onClick = { onSelectTab(CustomDisplayTab.RESOLUTION) },
                        leadingIcon = {
                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text(stringResource(R.string.custom_res_tab)) },
                        modifier = Modifier.testTag("custom_tab_resolution")
                    )
                    FilterChip(
                        selected = activeTab == CustomDisplayTab.RATIO,
                        onClick = { onSelectTab(CustomDisplayTab.RATIO) },
                        leadingIcon = {
                            Icon(Icons.Filled.AspectRatio, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text(stringResource(R.string.custom_ratio_tab)) },
                        modifier = Modifier.testTag("custom_tab_ratio")
                    )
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

            Spacer(Modifier.height(8.dp))

            when (activeTab) {
                CustomDisplayTab.RESOLUTION -> {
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
                                    onApplyCustomResolution(lastCustomWidth, lastCustomHeight)
                                },
                                label = { Text("Last: ${lastCustomWidth}×${lastCustomHeight}", style = MonoTextStyle) },
                                modifier = Modifier.testTag("quick_res_last_custom")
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
                                    onApplyCustomResolution(preset.width, preset.height)
                                },
                                label = { Text(preset.label, style = MonoTextStyle) },
                                modifier = Modifier.testTag("quick_res_${preset.width}x${preset.height}")
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = widthInput,
                            onValueChange = { raw -> widthInput = raw.filter { it.isDigit() }.take(4) },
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
                            onValueChange = { raw -> heightInput = raw.filter { it.isDigit() }.take(4) },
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
                                        onApplyCustomResolution(parsedW, parsedH)
                                    }
                                }
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("custom_res_height_input")
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val hintText = if (alignedPreviewW != null && alignedPreviewH != null) {
                            val ratioLabel = AspectRatioOption.fromDimensions(alignedPreviewW, alignedPreviewH).label
                            val wasAdjusted = alignedPreviewW != parsedW || alignedPreviewH != parsedH
                            if (wasAdjusted) {
                                "Even-aligned: ${alignedPreviewW}×${alignedPreviewH} ($ratioLabel)"
                            } else {
                                "Exact: ${alignedPreviewW}×${alignedPreviewH} ($ratioLabel)"
                            }
                        } else {
                            "Enter ${StreamConfig.MIN_STREAM_EDGE}–${StreamConfig.MAX_STREAM_EDGE} px"
                        }
                        Text(
                            text = hintText,
                            style = MonoTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                if (parsedW != null && parsedH != null) {
                                    onApplyCustomResolution(parsedW, parsedH)
                                }
                            },
                            enabled = validRes,
                            modifier = Modifier.testTag("apply_custom_res_button")
                        ) {
                            Text(stringResource(R.string.action_apply))
                        }
                    }
                }

                CustomDisplayTab.RATIO -> {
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
                                    onApplyCustomRatio(lastCustomRatioW, lastCustomRatioH)
                                },
                                label = { Text("Last: ${savedOpt.label}", style = MonoTextStyle) },
                                modifier = Modifier.testTag("quick_ratio_last_custom")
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
                                modifier = Modifier.testTag("quick_ratio_${preset.id}")
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                        Text(
                            text = ":",
                            style = MaterialTheme.typography.titleMedium,
                            color = SignalCyan
                        )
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
                                        onApplyCustomRatio(parsedRatioW, parsedRatioH)
                                    }
                                }
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("custom_ratio_h_input")
                        )
                    }

                    Spacer(Modifier.height(8.dp))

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
                                    onApplyCustomRatio(parsedRatioW, parsedRatioH)
                                }
                            },
                            enabled = validRatio,
                            modifier = Modifier.testTag("apply_custom_ratio_button")
                        ) {
                            Text(stringResource(R.string.action_apply))
                        }
                    }
                }
            }
        }
    }
}
