package com.example.ui.components

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.modules.ClientRoutingPreference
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
    autoLabel: String = "Auto",
    embeddedLabel: String = "Embedded",
    externalLabel: String = "External",
    chipModifier: Modifier = Modifier
) {
    ClientRoutingPreference.entries.forEach { pref ->
        val shortLabel = when (pref) {
            ClientRoutingPreference.AUTO_PREFER_APP -> autoLabel
            ClientRoutingPreference.EMBEDDED -> embeddedLabel
            ClientRoutingPreference.EXTERNAL_APP -> externalLabel
        }
        FilterChip(
            selected = selected == pref,
            onClick = { onSelect(pref) },
            label = {
                Text(
                    text = shortLabel,
                    style = MonoTextStyle,
                    maxLines = 1,
                    softWrap = false
                )
            },
            modifier = if (testTagPrefix != null) {
                chipModifier.testTag("${testTagPrefix}_${pref.id}")
            } else {
                chipModifier
            }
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
                style = MonoTextStyle,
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
                style = MonoTextStyle,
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
                style = MonoTextStyle,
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
    isPassword: Boolean = false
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
