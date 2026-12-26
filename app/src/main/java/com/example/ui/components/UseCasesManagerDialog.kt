package com.example.ui.components

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.icons.filled.RestartAlt

private const val PREFS_USE_CASES = "docklink_use_cases_prefs"
private const val KEY_ORDERED_IDS = "ordered_preset_ids"
private const val KEY_DISABLED_IDS = "disabled_preset_ids"

data class UseCasesPreferencesState(
    val orderedPresets: List<DockUseCasePreset> = DockUseCasePreset.entries,
    val disabledIds: Set<String> = DockUseCasePreset.DEFAULT_DISABLED_IDS
) {
    val enabledOrderedPresets: List<DockUseCasePreset>
        get() = orderedPresets.filterNot { it.id in disabledIds }
}

fun loadUseCasesPrefs(context: Context): UseCasesPreferencesState {
    val prefs = context.getSharedPreferences(PREFS_USE_CASES, Context.MODE_PRIVATE)
    val rawOrder = prefs.getString(KEY_ORDERED_IDS, null)
    val parsedOrder = rawOrder
        ?.split(',')
        ?.mapNotNull { id -> DockUseCasePreset.entries.firstOrNull { it.id == id } }
        .orEmpty()
    val fullOrder = (parsedOrder + DockUseCasePreset.entries).distinct()
    val disabled = if (prefs.contains(KEY_DISABLED_IDS)) {
        prefs.getStringSet(KEY_DISABLED_IDS, emptySet())?.toSet().orEmpty()
    } else {
        DockUseCasePreset.DEFAULT_DISABLED_IDS
    }
    return UseCasesPreferencesState(
        orderedPresets = fullOrder,
        disabledIds = disabled
    )
}

fun saveUseCasesPrefs(context: Context, state: UseCasesPreferencesState) {
    val prefs = context.getSharedPreferences(PREFS_USE_CASES, Context.MODE_PRIVATE)
    prefs.edit()
        .putString(KEY_ORDERED_IDS, state.orderedPresets.joinToString(",") { it.id })
        .putStringSet(KEY_DISABLED_IDS, state.disabledIds)
        .apply()
}

@Composable
fun UseCasesManagerDialog(
    state: UseCasesPreferencesState,
    activePresetId: String?,
    readiness: UseCaseReadiness,
    onToggleEnabled: (DockUseCasePreset, Boolean) -> Unit,
    onMoveUp: (DockUseCasePreset) -> Unit,
    onMoveDown: (DockUseCasePreset) -> Unit,
    onReset: () -> Unit,
    onSelectAll: () -> Unit,
    onUnselectAll: () -> Unit,
    onOpenSetup: (DockUseCasePreset) -> Unit,
    onApplyPreset: (DockUseCasePreset) -> Unit,
    onDismiss: () -> Unit
) {
    val enabledCount = state.enabledOrderedPresets.size
    val totalCount = state.orderedPresets.size
    val allSelected = totalCount > 0 && enabledCount == totalCount

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .testTag("use_cases_manager_dialog")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("use_cases_manager_close_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.action_cancel)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.use_cases_deck_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.use_cases_manager_count, enabledCount, totalCount),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    TextButton(
                        onClick = onReset,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("use_cases_manager_reset_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.size(4.dp))
                        Text(
                            text = stringResource(R.string.use_cases_manager_reset),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.use_cases_manager_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = allSelected,
                        onClick = {
                            if (allSelected) onUnselectAll() else onSelectAll()
                        },
                        label = {
                            Text(
                                text = stringResource(
                                    if (allSelected) {
                                        R.string.use_cases_unselect_all
                                    } else {
                                        R.string.use_cases_select_all
                                    }
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier.testTag("use_cases_manager_toggle_all_chip")
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    itemsIndexed(state.orderedPresets, key = { _, preset -> preset.id }) { index, preset ->
                        val isEnabled = preset.id !in state.disabledIds
                        val isSelected = activePresetId == preset.id
                        val isReady = isUseCasePresetReady(preset, readiness)
                        val accent = useCaseAccentColor(preset)

                        Surface(
                            onClick = {
                                onApplyPreset(preset)
                                onDismiss()
                            },
                            shape = RoundedCornerShape(16.dp),
                            color = if (isEnabled) {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLowest
                            },
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) accent else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .alpha(if (isEnabled) 1f else 0.62f)
                                .testTag("use_cases_manager_item_${preset.id}")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(accent.copy(alpha = 0.18f))
                                    ) {
                                        Icon(
                                            imageVector = preset.icon,
                                            contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = stringResource(preset.titleRes),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = accent.copy(alpha = 0.14f)
                                            ) {
                                                Text(
                                                    text = stringResource(preset.badgeRes),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = accent,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            Text(
                                                text = if (isReady) {
                                                    stringResource(R.string.use_case_setup_ready)
                                                } else {
                                                    stringResource(R.string.use_case_setup_needed)
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isReady) {
                                                    MaterialTheme.colorScheme.secondary
                                                } else {
                                                    MaterialTheme.colorScheme.tertiary
                                                },
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    Switch(
                                        checked = isEnabled,
                                        onCheckedChange = { onToggleEnabled(preset, it) },
                                        modifier = Modifier.testTag("use_case_toggle_${preset.id}")
                                    )
                                }

                                Text(
                                    text = stringResource(preset.subtitleRes),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        FilterChip(
                                            selected = true,
                                            onClick = { onOpenSetup(preset) },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Filled.Info,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = stringResource(R.string.use_cases_apply_action),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = accent.copy(alpha = 0.14f),
                                                selectedLabelColor = accent,
                                                selectedLeadingIconColor = accent
                                            ),
                                            border = null,
                                            modifier = Modifier.testTag("use_case_manager_setup_${preset.id}")
                                        )
                                        FilterChip(
                                            selected = true,
                                            onClick = {
                                                onApplyPreset(preset)
                                                onDismiss()
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Filled.PlayArrow,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = stringResource(R.string.use_cases_open_action),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
                                            ),
                                            border = null,
                                            modifier = Modifier.testTag("use_case_manager_open_${preset.id}")
                                        )
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = { onMoveUp(preset) },
                                            enabled = index > 0,
                                            modifier = Modifier.testTag("use_case_move_up_${preset.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.KeyboardArrowUp,
                                                contentDescription = stringResource(R.string.use_cases_move_up_cd)
                                            )
                                        }
                                        IconButton(
                                            onClick = { onMoveDown(preset) },
                                            enabled = index < state.orderedPresets.lastIndex,
                                            modifier = Modifier.testTag("use_case_move_down_${preset.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.KeyboardArrowDown,
                                                contentDescription = stringResource(R.string.use_cases_move_down_cd)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
