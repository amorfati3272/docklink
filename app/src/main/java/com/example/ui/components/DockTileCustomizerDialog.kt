package com.example.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.DockTileCustomConfig
import com.example.data.DockTileOrientation
import com.example.data.DockTileWidgetStyle
import com.example.data.FreeformDeckFeature
import com.example.data.FreeformDockDeck
import com.example.data.LinkQuickToggleOption

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DockTileCustomizerDialog(
    deckTitle: String,
    initialConfig: DockTileCustomConfig,
    onDismiss: () -> Unit,
    onSave: (DockTileCustomConfig) -> Unit,
    onOpenDeckSheet: (() -> Unit)? = null
) {
    var orientation by remember(initialConfig) { mutableStateOf(initialConfig.orientation) }
    var widgetStyle by remember(initialConfig) { mutableStateOf(initialConfig.widgetStyle) }
    var selectedToggles by remember(initialConfig) { mutableStateOf(initialConfig.quickToggleIds) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Customize $deckTitle",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Tile Orientation & Size",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DockTileOrientation.entries.forEach { option ->
                        FilterChip(
                            selected = orientation == option,
                            onClick = { orientation = option },
                            label = { Text("${option.label} (${option.shortLabel})", maxLines = 1, softWrap = false) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("tile_customizer_orient_${option.id}")
                        )
                    }
                }
                Text(
                    text = orientation.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Text(
                    text = "One UI Widget Scheme",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DockTileWidgetStyle.entries.forEach { style ->
                        FilterChip(
                            selected = widgetStyle == style,
                            onClick = { widgetStyle = style },
                            label = { Text(style.label, maxLines = 1, softWrap = false) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("tile_customizer_widget_${style.id}")
                        )
                    }
                }
                Text(
                    text = widgetStyle.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (widgetStyle == DockTileWidgetStyle.QUICK_TOGGLES ||
                    widgetStyle == DockTileWidgetStyle.AUTO ||
                    widgetStyle == DockTileWidgetStyle.MEDIA_CONTROLS
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = "Quick Toggles (up to 6)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LinkQuickToggleOption.entries.forEach { toggle ->
                            val isSelected = toggle.id in selectedToggles
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    val updated = if (isSelected) {
                                        (selectedToggles - toggle.id).ifEmpty { listOf(toggle.id) }
                                    } else {
                                        (selectedToggles + toggle.id).distinct().take(6)
                                    }
                                    selectedToggles = updated
                                },
                                label = { Text(toggle.shortLabel, maxLines = 1, softWrap = false) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("tile_customizer_toggle_${toggle.id}")
                            )
                        }
                    }
                }
            }
        },
        dismissButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onOpenDeckSheet != null) {
                    TextButton(
                        onClick = {
                            onDismiss()
                            onOpenDeckSheet()
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Deck Panel")
                    }
                    Spacer(Modifier.width(4.dp))
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        initialConfig.copy(
                            orientation = orientation,
                            widgetStyle = widgetStyle,
                            quickToggleIds = LinkQuickToggleOption.sanitizeIds(selectedToggles)
                        )
                    )
                    onDismiss()
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("tile_customizer_save_btn")
            ) {
                Text("Save")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FreeformDeckEditorDialog(
    initialDeck: FreeformDockDeck?,
    onDismiss: () -> Unit,
    onSave: (FreeformDockDeck) -> Unit,
    onDelete: ((String) -> Unit)? = null
) {
    val isEditing = initialDeck != null
    var title by remember(initialDeck) {
        mutableStateOf(initialDeck?.title ?: "Media Remote")
    }
    var subtitle by remember(initialDeck) {
        mutableStateOf(initialDeck?.subtitle ?: "")
    }
    var feature by remember(initialDeck) {
        mutableStateOf(initialDeck?.feature ?: FreeformDeckFeature.MEDIA_DECK)
    }
    var actionKey by remember(initialDeck) {
        mutableStateOf(
            initialDeck?.actionKey ?: FreeformDockDeck.defaultActionKey(FreeformDeckFeature.MEDIA_DECK)
        )
    }
    var tapToChangeEnabled by remember(initialDeck) {
        mutableStateOf(initialDeck?.tapToChangeEnabled ?: false)
    }
    var orientation by remember(initialDeck) {
        mutableStateOf(initialDeck?.orientation ?: DockTileOrientation.HORIZONTAL)
    }
    var widgetStyle by remember(initialDeck) {
        mutableStateOf(initialDeck?.widgetStyle ?: DockTileWidgetStyle.AUTO)
    }
    var selectedToggles by remember(initialDeck) {
        mutableStateOf(initialDeck?.quickToggleIds ?: LinkQuickToggleOption.DEFAULT_IDS)
    }
    var accentKey by remember(initialDeck) {
        mutableStateOf(initialDeck?.accentKey ?: "primary")
    }

    val options = remember(feature) { FreeformDeckFeature.let { FreeformDockDeck.optionsForFeature(feature) } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isEditing) "Edit Freeform Deck" else "New Freeform Deck",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(36) },
                    label = { Text("Deck Title") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("freeform_editor_title_input")
                )

                OutlinedTextField(
                    value = subtitle,
                    onValueChange = { subtitle = it.take(72) },
                    label = { Text("Subtitle (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Feature",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FreeformDeckFeature.entries.forEach { item ->
                        FilterChip(
                            selected = feature == item,
                            onClick = {
                                val changed = feature != item
                                feature = item
                                if (changed) {
                                    actionKey = FreeformDockDeck.defaultActionKey(item)
                                    if (!isEditing && title in FreeformDeckFeature.entries.map { it.label } + "Media Remote") {
                                        title = item.label
                                    }
                                }
                            },
                            label = { Text(item.label, maxLines = 1, softWrap = false) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("freeform_editor_feature_${item.id}")
                        )
                    }
                }

                Text(
                    text = "Direct Action",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    options.forEach { opt ->
                        FilterChip(
                            selected = actionKey == opt.key,
                            onClick = { actionKey = opt.key },
                            label = { Text(opt.label, maxLines = 1, softWrap = false) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("freeform_editor_action_${opt.key}")
                        )
                    }
                }

                if (options.size > 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Banner tap-to-change pill",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Text(
                                text = "Show a quick switch pill beside the banner action button",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = tapToChangeEnabled,
                            onCheckedChange = { tapToChangeEnabled = it },
                            modifier = Modifier.testTag("freeform_editor_tap_to_change_switch")
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Text(
                    text = "Grid Layout & One UI Widget",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DockTileOrientation.entries.forEach { opt ->
                        FilterChip(
                            selected = orientation == opt,
                            onClick = { orientation = opt },
                            label = { Text("${opt.label} (${opt.shortLabel})", maxLines = 1, softWrap = false) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("freeform_editor_orient_${opt.id}")
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DockTileWidgetStyle.entries.forEach { style ->
                        FilterChip(
                            selected = widgetStyle == style,
                            onClick = { widgetStyle = style },
                            label = { Text(style.label, maxLines = 1, softWrap = false) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("freeform_editor_widget_${style.id}")
                        )
                    }
                }

                if (widgetStyle == DockTileWidgetStyle.QUICK_TOGGLES ||
                    (widgetStyle == DockTileWidgetStyle.AUTO && feature == FreeformDeckFeature.QUICK_TOGGLE)
                ) {
                    Text(
                        text = "Grid Quick Toggles",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LinkQuickToggleOption.entries.forEach { toggle ->
                            val isSelected = toggle.id in selectedToggles
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    val updated = if (isSelected) {
                                        (selectedToggles - toggle.id).ifEmpty { listOf(toggle.id) }
                                    } else {
                                        (selectedToggles + toggle.id).distinct().take(6)
                                    }
                                    selectedToggles = updated
                                },
                                label = { Text(toggle.shortLabel, maxLines = 1, softWrap = false) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }

                Text(
                    text = "Accent Color",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("primary" to "Primary", "secondary" to "Secondary", "tertiary" to "Tertiary")
                        .forEach { (key, label) ->
                            FilterChip(
                                selected = accentKey == key,
                                onClick = { accentKey = key },
                                label = { Text(label, maxLines = 1, softWrap = false) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                }
            }
        },
        dismissButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (initialDeck != null && onDelete != null) {
                    TextButton(
                        onClick = {
                            onDelete(initialDeck.id)
                            onDismiss()
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("freeform_editor_delete_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = "Delete deck",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanTitle = title.trim().ifBlank { feature.label }
                    val id = initialDeck?.id ?: "ff_${System.currentTimeMillis()}"
                    onSave(
                        FreeformDockDeck(
                            id = id,
                            title = cleanTitle,
                            subtitle = subtitle.trim(),
                            feature = feature,
                            actionKey = actionKey,
                            tapToChangeEnabled = tapToChangeEnabled,
                            orientation = orientation,
                            widgetStyle = widgetStyle,
                            quickToggleIds = LinkQuickToggleOption.sanitizeIds(selectedToggles),
                            accentKey = accentKey,
                            isVisible = initialDeck?.isVisible ?: true
                        )
                    )
                    onDismiss()
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("freeform_editor_save_btn")
            ) {
                Text("Save")
            }
        }
    )
}
