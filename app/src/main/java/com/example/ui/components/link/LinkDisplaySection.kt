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
import com.example.ui.icons.filled.AspectRatio
import com.example.ui.icons.filled.Bedtime
import com.example.ui.icons.filled.BrightnessAuto
import com.example.ui.icons.filled.BrightnessHigh
import com.example.ui.icons.filled.BrightnessLow
import com.example.ui.icons.filled.DarkMode
import com.example.ui.icons.filled.NightlightRound
import com.example.ui.icons.filled.PowerSettingsNew
import com.example.ui.icons.filled.ScreenLockRotation
import com.example.ui.icons.filled.ScreenRotation
import com.example.ui.icons.filled.Speed
import com.example.ui.icons.filled.Timer
import com.example.ui.icons.filled.Tune
import com.example.ui.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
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
import com.example.core.link.LinkDisplayFormFactor
import com.example.core.link.LinkDisplayPresetHelper
import com.example.ui.components.DockCompactLabelButton
import com.example.ui.components.MachinedCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SettingOptionChipStrip
import com.example.ui.components.SettingToggleChip
import com.example.ui.components.SettingToggleChipFlow
import com.example.ui.components.ToggleChipSpec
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

private val DENSITY_PRESETS = listOf(280, 320, 400, 480, 560)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LinkDisplaySection(
    state: DisplayControlState,
    showWriteSettingsHint: Boolean = false,
    onOpenWriteSettings: () -> Unit = {},
    isWatchTarget: Boolean = false,
    isTvTarget: Boolean = false,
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
    val formFactor = remember(state.physicalResolution, isWatchTarget, isTvTarget) {
        LinkDisplayPresetHelper.detectFormFactor(
            physicalResolution = state.physicalResolution,
            isWatchHint = isWatchTarget,
            isTvHint = isTvTarget
        )
    }
    val resolutionPresets = remember(formFactor) {
        LinkDisplayPresetHelper.presetsFor(formFactor)
    }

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
        var isDraggingBrightness by remember { mutableStateOf(false) }
        var localBright by remember { mutableFloatStateOf(state.brightness.toFloat()) }
        androidx.compose.runtime.LaunchedEffect(state.brightness, isDraggingBrightness) {
            if (!isDraggingBrightness) {
                localBright = state.brightness.toFloat()
            }
        }
        val pct = ((localBright / 255f) * 100f).roundToInt().coerceIn(0, 100)
        CollapsibleLinkCard(
            title = stringResource(R.string.link_brightness_power),
            icon = Icons.Filled.BrightnessHigh,
            testTag = "link_card_brightness_power",
            initiallyExpanded = true,
            collapsedSummary = "$pct% • ${if (state.autoBrightness) stringResource(R.string.label_auto) else stringResource(R.string.label_manual)}",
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
            if (showWriteSettingsHint) {
                AssistChip(
                    onClick = onOpenWriteSettings,
                    label = {
                        Text(
                            text = "Allow Modify System Settings",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("link_display_write_settings_chip")
                )
                Spacer(Modifier.height(4.dp))
            }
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
                onValueChange = {
                    isDraggingBrightness = true
                    localBright = it
                },
                onValueChangeFinished = {
                    isDraggingBrightness = false
                    onSetBrightness(localBright.roundToInt())
                },
                valueRange = 1f..255f,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("link_brightness_slider")
            )

            SettingToggleChipFlow(
                items = listOf(
                    ToggleChipSpec(
                        label = stringResource(R.string.link_auto_brightness),
                        selected = state.autoBrightness,
                        onToggle = onSetAutoBrightness,
                        testTag = "link_auto_brightness_switch",
                        icon = Icons.Filled.BrightnessAuto
                    ),
                    ToggleChipSpec(
                        label = stringResource(R.string.link_keep_awake),
                        selected = state.keepScreenAwake,
                        onToggle = onSetKeepScreenAwake,
                        testTag = "link_keep_awake_switch"
                    )
                )
            )

            Spacer(Modifier.height(8.dp))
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
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("link_timeout_$label")
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.link_forced_orientation),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (state.autoRotation) stringResource(R.string.label_auto) else state.forcedOrientation.shortLabel,
                    style = MonoTextStyle,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(Modifier.height(4.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                FilterChip(
                    selected = state.autoRotation,
                    onClick = { onSetAutoRotation(!state.autoRotation) },
                    leadingIcon = {
                        Icon(
                            imageVector = if (state.autoRotation) Icons.Filled.ScreenRotation else Icons.Filled.ScreenLockRotation,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text(stringResource(R.string.label_auto), maxLines = 1, softWrap = false) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("link_auto_rotation_switch")
                )
                FilterChip(
                    selected = false,
                    onClick = {
                        val nextRot = (state.forcedOrientation.rotationValue + 3) % 4
                        onSetForcedOrientation(ForcedOrientation.fromInt(nextRot))
                    },
                    label = { Text("-90°", maxLines = 1, softWrap = false) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("link_orient_minus_90")
                )
                FilterChip(
                    selected = false,
                    onClick = {
                        val nextRot = (state.forcedOrientation.rotationValue + 1) % 4
                        onSetForcedOrientation(ForcedOrientation.fromInt(nextRot))
                    },
                    label = { Text("+90°", maxLines = 1, softWrap = false) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("link_orient_plus_90")
                )
                FilterChip(
                    selected = !state.autoRotation && state.forcedOrientation == ForcedOrientation.REVERSE_PORTRAIT,
                    onClick = { onSetForcedOrientation(ForcedOrientation.REVERSE_PORTRAIT) },
                    label = { Text("Flip", maxLines = 1, softWrap = false) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("link_orient_flip")
                )
                FilterChip(
                    selected = !state.autoRotation && state.forcedOrientation == ForcedOrientation.PORTRAIT,
                    onClick = { onSetForcedOrientation(ForcedOrientation.PORTRAIT) },
                    label = { Text("Reset", maxLines = 1, softWrap = false) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("link_orient_reset")
                )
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
            Spacer(Modifier.height(4.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                DarkModeState.entries.forEach { mode ->
                    FilterChip(
                        selected = state.darkMode == mode,
                        onClick = { onSetDarkMode(mode) },
                        label = { Text(mode.label, maxLines = 1, softWrap = false) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("link_dark_mode_${mode.cmdArg}")
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            SettingToggleChipFlow(
                items = buildList {
                    add(
                        ToggleChipSpec(
                            label = stringResource(R.string.link_night_light),
                            selected = state.nightLightEnabled,
                            onToggle = onSetNightLight,
                            testTag = "link_night_light_switch",
                            icon = Icons.Filled.NightlightRound
                        )
                    )
                    add(
                        ToggleChipSpec(
                            label = stringResource(R.string.link_extra_dim),
                            selected = state.extraDimEnabled,
                            onToggle = { onSetExtraDim(it, null) },
                            testTag = "link_extra_dim_switch",
                            icon = Icons.Filled.BrightnessLow
                        )
                    )
                    if (state.aodSupported) {
                        add(
                            ToggleChipSpec(
                                label = stringResource(R.string.link_aod),
                                selected = state.aodEnabled,
                                onToggle = onSetAlwaysOnDisplay,
                                testTag = "link_aod_switch",
                                icon = Icons.Filled.Bedtime
                            )
                        )
                    }
                }
            )

            if (state.extraDimEnabled) {
                Spacer(Modifier.height(6.dp))
                val dimPresets = listOf(20, 40, 60, 80, 100)
                SettingOptionChipStrip(
                    title = stringResource(R.string.link_extra_dim_intensity),
                    valueBadge = "${state.extraDimIntensity}%",
                    options = dimPresets,
                    selected = dimPresets.minByOrNull { kotlin.math.abs(it - state.extraDimIntensity) } ?: 60,
                    labelOf = { "$it%" },
                    onSelect = { pct -> onSetExtraDim(true, pct) }
                )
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
                DockCompactLabelButton(
                    label = stringResource(R.string.custom_res_chip),
                    onClick = { showCustomResDialog = true }
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                FilterChip(
                    selected = state.overrideResolution == null,
                    onClick = { onSetResolution(null) },
                    label = { Text(stringResource(R.string.action_reset), maxLines = 1, softWrap = false) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("link_res_reset")
                )
                resolutionPresets.forEach { preset ->
                    FilterChip(
                        selected = state.overrideResolution == preset.resolution,
                        onClick = { onSetResolution(preset.resolution) },
                        label = { Text("${preset.label} · ${preset.resolution}", maxLines = 1, softWrap = false) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("link_res_${preset.resolution}")
                    )
                }
            }
            if (formFactor == LinkDisplayFormFactor.WATCH) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Watch target detected — phone presets hidden; use Custom for manual display overrides.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                DockCompactLabelButton(
                    label = stringResource(R.string.custom_res_chip),
                    onClick = { showCustomDensityDialog = true }
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                FilterChip(
                    selected = state.overrideDensity == null,
                    onClick = { onSetDensity(null) },
                    label = { Text(stringResource(R.string.action_reset), maxLines = 1, softWrap = false) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("link_dpi_reset")
                )
                DENSITY_PRESETS.forEach { dpi ->
                    FilterChip(
                        selected = state.overrideDensity == dpi,
                        onClick = { onSetDensity(dpi) },
                        label = { Text("${dpi}dpi", maxLines = 1, softWrap = false) },
                        modifier = Modifier.heightIn(min = 48.dp)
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
                    label = { Text(stringResource(R.string.label_auto), maxLines = 1, softWrap = false) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("link_hz_auto")
                )
                rates.forEach { hz ->
                    FilterChip(
                        selected = state.peakRefreshRateHz.roundToInt() == hz,
                        onClick = { onSetRefreshRate(hz) },
                        label = { Text("${hz}Hz", maxLines = 1, softWrap = false) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("link_hz_$hz")
                    )
                }
            }
        }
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
    val wVal = wText.toIntOrNull()
    val hVal = hText.toIntOrNull()
    val wValid = wVal != null && wVal in 240..4320
    val hValid = hVal != null && hVal in 240..4320
    val isValid = wValid && hValid

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.link_custom_resolution_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = wText,
                        onValueChange = { wText = it.filter(Char::isDigit).take(4) },
                        label = { Text(stringResource(R.string.custom_width_label)) },
                        isError = !wValid,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = hText,
                        onValueChange = { hText = it.filter(Char::isDigit).take(4) },
                        label = { Text(stringResource(R.string.custom_height_label)) },
                        isError = !hValid,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (!isValid) {
                    Text(
                        text = "Enter width and height between 240 and 4320 px.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = isValid,
                onClick = {
                    if (wVal != null && hVal != null && isValid) {
                        onApply("${wVal}x${hVal}")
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
    val dpiVal = dpiText.toIntOrNull()
    val isValid = dpiVal != null && dpiVal in 120..720

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.link_custom_density_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = dpiText,
                    onValueChange = { dpiText = it.filter(Char::isDigit).take(3) },
                    label = { Text("DPI (120–720)") },
                    isError = !isValid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!isValid) {
                    Text(
                        text = "Enter DPI between 120 and 720.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = isValid,
                onClick = {
                    if (dpiVal != null && isValid) {
                        onApply(dpiVal)
                    }
                }
            ) { Text(stringResource(R.string.action_apply)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
