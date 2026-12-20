package com.example.ui.components.link

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.BrightnessLow
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.ScreenLockRotation
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.link.DarkModeState
import com.example.core.link.DisplayControlState
import com.example.core.link.ForcedOrientation
import com.example.ui.components.MachinedCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.MonoTextStyle
import kotlin.math.roundToInt

private val TIMEOUT_OPTIONS: List<Pair<Long, String>> = listOf(
    15_000L to "15s",
    30_000L to "30s",
    60_000L to "1m",
    120_000L to "2m",
    300_000L to "5m",
    600_000L to "10m",
    1_800_000L to "30m"
)

private val RESOLUTION_PRESETS = listOf("720x1600", "1080x2400", "1080x1920", "1440x3200")
private val DENSITY_PRESETS = listOf(280, 320, 400, 480, 560)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LinkDisplaySection(
    state: DisplayControlState,
    onSetBrightness: (Int) -> Unit,
    onSetAutoBrightness: (Boolean) -> Unit,
    onSetScreenTimeout: (Long) -> Unit,
    onSetAutoRotation: (Boolean) -> Unit,
    onSetForcedOrientation: (ForcedOrientation) -> Unit,
    onSetDarkMode: (DarkModeState) -> Unit,
    onSetNightLight: (Boolean) -> Unit,
    onSetResolution: (String?) -> Unit,
    onSetDensity: (Int?) -> Unit,
    onSetRefreshRate: (Int?) -> Unit,
    onSetScreenAwake: (Boolean) -> Unit,
    onSetKeepScreenAwake: (Boolean) -> Unit,
    onSetExtraDim: (Boolean, Int?) -> Unit,
    onSetAlwaysOnDisplay: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var showCustomResDialog by remember { mutableStateOf(false) }
    var showCustomDensityDialog by remember { mutableStateOf(false) }

    if (showCustomResDialog) {
        CustomResolutionDialog(
            currentRes = state.effectiveResolution,
            onDismiss = { showCustomResDialog = false },
            onApply = { res ->
                showCustomResDialog = false
                onSetResolution(res)
            }
        )
    }

    if (showCustomDensityDialog) {
        CustomDensityDialog(
            currentDpi = state.effectiveDensity.takeIf { it > 0 } ?: 420,
            onDismiss = { showCustomDensityDialog = false },
            onApply = { dpi ->
                showCustomDensityDialog = false
                onSetDensity(dpi)
            }
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Brightness & Screen Power
        var localBright by remember(state.brightness) { mutableFloatStateOf(state.brightness.toFloat()) }
        val pct = ((localBright / 255f) * 100f).roundToInt().coerceIn(0, 100)
        CollapsibleLinkCard(
            title = stringResource(R.string.link_brightness_power),
            icon = Icons.Filled.BrightnessHigh,
            testTag = "link_card_brightness_power",
            initiallyExpanded = true,
            collapsedSummary = "$pct% • ${if (state.autoBrightness) "Auto" else "Manual"}",
            trailing = {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (state.isScreenAwake) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = if (state.isScreenAwake) stringResource(R.string.link_screen_awake_badge)
                        else stringResource(R.string.link_screen_asleep_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.isScreenAwake) MaterialTheme.colorScheme.onSecondaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.link_brightness_label), style = MaterialTheme.typography.bodyMedium)
                Text("$pct%", style = MonoTextStyle, color = MaterialTheme.colorScheme.primary)
            }
            Slider(
                value = localBright,
                onValueChange = { localBright = it },
                onValueChangeFinished = { onSetBrightness(localBright.roundToInt()) },
                valueRange = 1f..255f,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("link_brightness_slider")
            )

            DisplayToggleRow(
                title = stringResource(R.string.link_auto_brightness),
                subtitle = stringResource(R.string.link_auto_brightness_desc),
                checked = state.autoBrightness,
                onCheckedChange = onSetAutoBrightness,
                testTag = "link_auto_brightness_switch"
            )

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilledTonalButton(
                    onClick = { onSetScreenAwake(true) },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("link_screen_wake_btn")
                ) {
                    Icon(Icons.Filled.WbSunny, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.link_wake_screen),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = { onSetScreenAwake(false) },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("link_screen_sleep_btn")
                ) {
                    Icon(Icons.Filled.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.link_sleep_screen),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            DisplayToggleRow(
                title = stringResource(R.string.link_keep_awake),
                subtitle = stringResource(R.string.link_keep_awake_desc),
                checked = state.keepScreenAwake,
                onCheckedChange = onSetKeepScreenAwake,
                testTag = "link_keep_awake_switch"
            )
        }

        // 2. Screen Timeout & Orientation
        val timeoutLabel = TIMEOUT_OPTIONS.firstOrNull { it.first == state.screenTimeoutMs }?.second
            ?: "${(state.screenTimeoutMs / 1000L).coerceAtLeast(0L)}s"
        CollapsibleLinkCard(
            title = stringResource(R.string.link_timeout_rotation),
            icon = Icons.Filled.Timer,
            testTag = "link_card_timeout_rotation",
            initiallyExpanded = true,
            collapsedSummary = "$timeoutLabel • ${if (state.autoRotation) "Auto-rotate" else state.forcedOrientation.shortLabel}"
        ) {
            Text(
                text = stringResource(R.string.link_screen_timeout_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                TIMEOUT_OPTIONS.forEach { (ms, label) ->
                    FilterChip(
                        selected = state.screenTimeoutMs == ms,
                        onClick = { onSetScreenTimeout(ms) },
                        label = { Text(label, maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("link_timeout_$label")
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            DisplayToggleRow(
                title = stringResource(R.string.link_auto_rotation),
                subtitle = stringResource(R.string.link_auto_rotation_desc),
                checked = state.autoRotation,
                onCheckedChange = onSetAutoRotation,
                testTag = "link_auto_rotation_switch"
            )

            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.link_forced_orientation),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ForcedOrientation.entries.forEach { orient ->
                        val selected = !state.autoRotation && state.forcedOrientation == orient
                        Surface(
                            onClick = { onSetForcedOrientation(orient) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) MaterialTheme.colorScheme.secondaryContainer
                            else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("link_orient_${orient.rotationValue}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = orient.shortLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Appearance & Eye Comfort (Dark Mode, Night Light, Extra Dim, AOD)
        val appearanceSummary = buildList {
            add(state.darkMode.label)
            if (state.nightLightEnabled) add("Night Light")
            if (state.extraDimEnabled) add("Extra Dim")
            if (state.aodSupported && state.aodEnabled) add("AOD")
        }.joinToString(" • ")
        CollapsibleLinkCard(
            title = stringResource(R.string.link_appearance_comfort),
            icon = Icons.Filled.DarkMode,
            testTag = "link_card_appearance_comfort",
            initiallyExpanded = true,
            collapsedSummary = appearanceSummary
        ) {
            Text(
                text = stringResource(R.string.link_dark_mode_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    DarkModeState.entries.forEach { mode ->
                        val selected = state.darkMode == mode
                        Surface(
                            onClick = { onSetDarkMode(mode) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) MaterialTheme.colorScheme.secondaryContainer
                            else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("link_dark_mode_${mode.cmdArg}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            DisplayToggleRow(
                title = stringResource(R.string.link_night_light),
                subtitle = stringResource(R.string.link_night_light_desc),
                checked = state.nightLightEnabled,
                onCheckedChange = onSetNightLight,
                testTag = "link_night_light_switch"
            )

            DisplayToggleRow(
                title = stringResource(R.string.link_extra_dim),
                subtitle = stringResource(R.string.link_extra_dim_desc),
                checked = state.extraDimEnabled,
                onCheckedChange = { onSetExtraDim(it, null) },
                testTag = "link_extra_dim_switch"
            )

            if (state.extraDimEnabled) {
                var localDim by remember(state.extraDimIntensity) { mutableFloatStateOf(state.extraDimIntensity.toFloat()) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.link_extra_dim_intensity),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text("${localDim.roundToInt()}%", style = MonoTextStyle)
                }
                Slider(
                    value = localDim,
                    onValueChange = { localDim = it },
                    onValueChangeFinished = { onSetExtraDim(true, localDim.roundToInt()) },
                    valueRange = 10f..100f,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (state.aodSupported) {
                DisplayToggleRow(
                    title = stringResource(R.string.link_aod),
                    subtitle = stringResource(R.string.link_aod_desc),
                    checked = state.aodEnabled,
                    onCheckedChange = onSetAlwaysOnDisplay,
                    testTag = "link_aod_switch"
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.link_aod), style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = stringResource(R.string.link_aod_unsupported),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // 4. Resolution, Density & Refresh Rate (collapsed by default)
        val geometrySummary = buildList {
            if (state.effectiveResolution.isNotBlank()) add(state.effectiveResolution)
            if (state.effectiveDensity > 0) add("${state.effectiveDensity}dpi")
            add("${state.activeRefreshRateHz.roundToInt()}Hz")
        }.joinToString(" • ")
        CollapsibleLinkCard(
            title = stringResource(R.string.link_geometry_refresh),
            icon = Icons.Filled.AspectRatio,
            testTag = "link_card_geometry_refresh",
            initiallyExpanded = false,
            collapsedSummary = geometrySummary
        ) {
            // Resolution
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.link_screen_resolution),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append("Active: ${state.effectiveResolution}")
                            if (state.overrideResolution != null && state.physicalResolution.isNotBlank()) {
                                append(" (Physical ${state.physicalResolution})")
                            }
                        },
                        style = MonoTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TextButton(
                    onClick = { showCustomResDialog = true },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(stringResource(R.string.custom_res_chip), maxLines = 1, softWrap = false)
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                FilterChip(
                    selected = state.overrideResolution == null,
                    onClick = { onSetResolution(null) },
                    label = { Text(stringResource(R.string.action_reset), maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("link_res_reset")
                )
                RESOLUTION_PRESETS.forEach { preset ->
                    FilterChip(
                        selected = state.overrideResolution == preset,
                        onClick = { onSetResolution(preset) },
                        label = { Text(preset, maxLines = 1, softWrap = false) }
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Display Density
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.link_display_density),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append("Active: ${if (state.effectiveDensity > 0) "${state.effectiveDensity} dpi" else "Unknown"}")
                            if (state.overrideDensity != null && state.physicalDensity > 0) {
                                append(" (Physical ${state.physicalDensity} dpi)")
                            }
                        },
                        style = MonoTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TextButton(
                    onClick = { showCustomDensityDialog = true },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(stringResource(R.string.custom_res_chip), maxLines = 1, softWrap = false)
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                FilterChip(
                    selected = state.overrideDensity == null,
                    onClick = { onSetDensity(null) },
                    label = { Text(stringResource(R.string.action_reset), maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("link_dpi_reset")
                )
                DENSITY_PRESETS.forEach { dpi ->
                    FilterChip(
                        selected = state.overrideDensity == dpi,
                        onClick = { onSetDensity(dpi) },
                        label = { Text("${dpi}dpi", maxLines = 1, softWrap = false) }
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Refresh Rate
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Speed, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text(
                        text = stringResource(R.string.link_refresh_rate),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "${state.activeRefreshRateHz.roundToInt()} Hz",
                    style = MonoTextStyle,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Spacer(Modifier.height(6.dp))
            val rates = (state.supportedRefreshRatesHz + listOf(60, 90, 120)).distinct().sorted()
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                FilterChip(
                    selected = state.peakRefreshRateHz <= 0f,
                    onClick = { onSetRefreshRate(null) },
                    label = { Text("Auto", maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("link_hz_auto")
                )
                rates.forEach { hz ->
                    FilterChip(
                        selected = state.peakRefreshRateHz.roundToInt() == hz,
                        onClick = { onSetRefreshRate(hz) },
                        label = { Text("${hz}Hz", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("link_hz_$hz")
                    )
                }
            }
        }
    }
}

@Composable
private fun DisplayToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun CustomResolutionDialog(
    currentRes: String,
    onDismiss: () -> Unit,
    onApply: (String) -> Unit
) {
    val parts = currentRes.split("x")
    var wText by remember { mutableStateOf(parts.getOrNull(0)?.filter(Char::isDigit).orEmpty().ifBlank { "1080" }) }
    var hText by remember { mutableStateOf(parts.getOrNull(1)?.filter(Char::isDigit).orEmpty().ifBlank { "1920" }) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.link_custom_resolution_title)) },
        text = {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = wText,
                    onValueChange = { wText = it.filter(Char::isDigit).take(4) },
                    label = { Text(stringResource(R.string.custom_width_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = hText,
                    onValueChange = { hText = it.filter(Char::isDigit).take(4) },
                    label = { Text(stringResource(R.string.custom_height_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val w = wText.toIntOrNull()
                    val h = hText.toIntOrNull()
                    if (w != null && h != null && w in 320..4320 && h in 320..4320) {
                        onApply("${w}x${h}")
                    }
                }
            ) { Text(stringResource(R.string.action_apply)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun CustomDensityDialog(
    currentDpi: Int,
    onDismiss: () -> Unit,
    onApply: (Int) -> Unit
) {
    var dpiText by remember { mutableStateOf(currentDpi.toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.link_custom_density_title)) },
        text = {
            OutlinedTextField(
                value = dpiText,
                onValueChange = { dpiText = it.filter(Char::isDigit).take(3) },
                label = { Text("DPI (120–720)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    val dpi = dpiText.toIntOrNull()
                    if (dpi != null && dpi in 120..720) {
                        onApply(dpi)
                    }
                }
            ) { Text(stringResource(R.string.action_apply)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
