package com.example.ui.components

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import com.example.ui.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.modules.ClientRoutingPreference
import com.example.ui.icons.filled.SwapHoriz
import com.example.ui.theme.MonoTextStyle

/**
 * Shared chip, routing-strip, separator, and inline-editor primitives reused across
 * Moonlight, Steam Link, Windows RDP, VNC, Chrome RD, and Extra Remote pipeline decks.
 */
@Composable
internal fun PipelineRoutingChips(
    selected: ClientRoutingPreference,
    onSelect: (ClientRoutingPreference) -> Unit,
    testTagPrefix: String? = null,
    autoLabel: String = stringResource(R.string.label_auto),
    embeddedLabel: String = stringResource(R.string.label_built_in),
    externalLabel: String = stringResource(R.string.label_app),
    hasEmbedded: Boolean = true,
    hasExternal: Boolean = true,
    chipModifier: Modifier = Modifier
) {
    val showEmbedded = hasEmbedded
    val showExternal = hasExternal
    val hasBoth = showEmbedded && showExternal
    val isExternal = selected == ClientRoutingPreference.EXTERNAL_APP

    if (hasBoth) {
        val activePref = if (isExternal) ClientRoutingPreference.EXTERNAL_APP else ClientRoutingPreference.EMBEDDED
        val nextPref = if (isExternal) ClientRoutingPreference.EMBEDDED else ClientRoutingPreference.EXTERNAL_APP
        val activeLabel = if (isExternal) externalLabel else embeddedLabel
        val activeIcon = if (isExternal) Icons.AutoMirrored.Filled.OpenInNew else Icons.Filled.PlayArrow
        val activeCd = if (isExternal) stringResource(R.string.label_external_app) else stringResource(R.string.label_built_in_player)
        FilterChip(
            selected = true,
            onClick = { onSelect(nextPref) },
            leadingIcon = {
                Icon(
                    imageVector = activeIcon,
                    contentDescription = activeCd,
                    modifier = Modifier.size(15.dp)
                )
            },
            label = {
                Text(
                    text = activeLabel,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    softWrap = false
                )
            },
            modifier = if (testTagPrefix != null) {
                chipModifier.testTag("${testTagPrefix}_${activePref.id}")
            } else {
                chipModifier
            }
        )
    }
}

/**
 * Standard fixed-size transport switcher tile shared across Link and Control headers so
 * cycling transports keeps a consistent 114.dp x 48.dp footprint with zero layout jitter.
 */
@Composable
fun StandardTransportCycleTile(
    label: String,
    icon: ImageVector,
    contentDescription: String,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    onClick: () -> Unit,
    testTag: String,
    trailingIcon: ImageVector? = Icons.Filled.SwapHoriz,
    stripChoices: List<StripChoice> = emptyList(),
    modifier: Modifier = Modifier
) {
    val tileContent: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = contentColor,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (trailingIcon != null) {
                Icon(
                    imageVector = trailingIcon,
                    contentDescription = null,
                    tint = contentColor.copy(alpha = 0.72f),
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
    if (stripChoices.isNotEmpty()) {
        TapCycleStripSurface(
            shape = RoundedCornerShape(14.dp),
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
            stripChoices = stripChoices,
            onClick = onClick,
            modifier = modifier
                .width(122.dp)
                .height(48.dp)
                .testTag(testTag),
            content = tileContent
        )
    } else {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(14.dp),
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
            modifier = modifier
                .width(122.dp)
                .height(48.dp)
                .testTag(testTag),
            content = tileContent
        )
    }
}

@Composable
internal fun PipelineActionChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String,
    emphasized: Boolean = false,
    destructive: Boolean = false,
    enabled: Boolean = true
) {
    FilterChip(
        selected = emphasized,
        enabled = enabled,
        onClick = onClick,
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(15.dp)
            )
        },
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                softWrap = false
            )
        },
        colors = when {
            destructive -> FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer,
                selectedLeadingIconColor = MaterialTheme.colorScheme.onErrorContainer
            )
            emphasized -> FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
            )
            else -> FilterChipDefaults.filterChipColors()
        },
        modifier = Modifier.testTag(testTag)
    )
}

@Composable
internal fun PipelineFeatureChip(
    selected: Boolean,
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(15.dp)
            )
        },
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                softWrap = false
            )
        },
        modifier = Modifier.testTag(testTag)
    )
}

@Composable
internal fun PipelineEditableChip(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
    testTag: String
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        trailingIcon = {
            Icon(
                imageVector = Icons.Filled.Edit,
                contentDescription = null,
                modifier = Modifier.size(13.dp)
            )
        },
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                softWrap = false
            )
        },
        modifier = Modifier.testTag(testTag)
    )
}

/**
 * Animated inline text field with a confirm checkmark button, used for editing hosts,
 * ports, MAC addresses, credentials, and custom URLs inside compact remote-desktop decks.
 */
@Composable
internal fun PipelineInlineFieldEditor(
    visible: Boolean,
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    onDone: () -> Unit,
    testTag: String,
    doneButtonTestTag: String? = null,
    @StringRes doneContentDescriptionResId: Int = R.string.action_save,
    isPassword: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default
) {
    AnimatedVisibility(
        visible = visible,
        enter = DockMotion.rowEnter,
        exit = DockMotion.rowExit
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                label = { Text(label, maxLines = 1) },
                placeholder = { Text(placeholder, style = MonoTextStyle) },
                singleLine = true,
                textStyle = MonoTextStyle,
                keyboardOptions = keyboardOptions,
                visualTransformation = if (isPassword) {
                    PasswordVisualTransformation()
                } else {
                    VisualTransformation.None
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag(testTag)
            )
            IconButton(
                onClick = onDone,
                modifier = if (doneButtonTestTag != null) Modifier.testTag(doneButtonTestTag) else Modifier
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = stringResource(doneContentDescriptionResId),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

/**
 * Subtle vertical hairline divider used inside scrollable chip strips to visually separate
 * distinct feature groups that share the same row.
 */
@Composable
fun ChipGroupSeparator(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .padding(horizontal = 4.dp)
            .width(1.dp)
            .height(18.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
    )
}

/**
 * Data specification for a boolean toggle rendered as a compact Material 3 FilterChip.
 */
data class ToggleChipSpec(
    val label: String,
    val selected: Boolean,
    val onToggle: (Boolean) -> Unit,
    val testTag: String? = null,
    val icon: ImageVector? = null,
    val enabled: Boolean = true,
    val destructive: Boolean = false
)

/**
 * Single tactile boolean toggle chip with guaranteed 48.dp touch target and checkmark feedback.
 */
@Composable
fun SettingToggleChip(
    label: String,
    selected: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    destructive: Boolean = false,
    monoStyle: Boolean = false
) {
    FilterChip(
        selected = selected,
        enabled = enabled,
        onClick = { onToggle(!selected) },
        leadingIcon = when {
            icon != null -> {
                {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            selected -> {
                {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
            else -> null
        },
        label = {
            Text(
                text = label,
                style = if (monoStyle) MonoTextStyle else MaterialTheme.typography.labelMedium,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        },
        colors = if (destructive) {
            FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer,
                selectedLeadingIconColor = MaterialTheme.colorScheme.onErrorContainer
            )
        } else {
            FilterChipDefaults.filterChipColors()
        },
        modifier = modifier.then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    )
}

/**
 * Wrapping FlowRow of boolean toggle chips replacing stacked Switch rows across settings panels.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingToggleChipFlow(
    items: List<ToggleChipSpec>,
    modifier: Modifier = Modifier,
    monoStyle: Boolean = false
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        items.forEach { spec ->
            SettingToggleChip(
                label = spec.label,
                selected = spec.selected,
                onToggle = spec.onToggle,
                testTag = spec.testTag,
                icon = spec.icon,
                enabled = spec.enabled,
                destructive = spec.destructive,
                monoStyle = monoStyle
            )
        }
    }
}

/**
 * Labeled preset chip strip replacing discrete stepped sliders (MTU, Keepalive, Quality, Deadzone, etc.).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> SettingOptionChipStrip(
    title: String,
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    valueBadge: String? = null,
    subtitle: String? = null,
    testTagPrefix: String? = null,
    optionTagOf: ((T) -> String)? = null,
    wrap: Boolean = false,
    monoLabels: Boolean = true
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (valueBadge != null) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = valueBadge,
                    style = MonoTextStyle,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        if (!subtitle.isNullOrBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(4.dp))
        val renderChips: @Composable () -> Unit = {
            options.forEach { option ->
                val tag = if (testTagPrefix != null) {
                    val suffix = optionTagOf?.invoke(option) ?: option.toString()
                    "${testTagPrefix}_$suffix"
                } else null
                FilterChip(
                    selected = option == selected,
                    onClick = { onSelect(option) },
                    label = {
                        Text(
                            text = labelOf(option),
                            style = if (monoLabels) MonoTextStyle else MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = if (tag != null) Modifier.testTag(tag) else Modifier
                )
            }
        }
        if (wrap) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                renderChips()
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                renderChips()
            }
        }
    }
}

