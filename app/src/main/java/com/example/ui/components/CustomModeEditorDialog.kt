package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Laptop
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.model.CustomDockMode
import com.example.core.model.RemoteMode
import com.example.core.model.ResolutionLabelStyle
import com.example.core.model.ResolutionTier
import com.example.core.model.StreamConfig
import com.example.ui.theme.MonoTextStyle
import kotlin.math.abs
import kotlin.math.roundToInt

fun resolveCustomModeIcon(iconKey: String): ImageVector = when (iconKey) {
    "tv" -> Icons.Filled.Tv
    "laptop" -> Icons.Filled.Laptop
    "gamepad" -> Icons.Filled.SportsEsports
    "movie" -> Icons.Filled.Movie
    "music" -> Icons.Filled.MusicNote
    "book" -> Icons.AutoMirrored.Filled.MenuBook
    "work" -> Icons.Filled.Work
    "code" -> Icons.Filled.Code
    "bolt" -> Icons.Filled.Bolt
    "night" -> Icons.Filled.NightsStay
    "camera" -> Icons.Filled.Videocam
    else -> Icons.Filled.Star
}

@Composable
fun CustomModeEditorDialog(
    initialMode: CustomDockMode? = null,
    currentConfig: StreamConfig,
    resolutionLabelStyle: ResolutionLabelStyle = ResolutionLabelStyle.PIXELS,
    onDismiss: () -> Unit,
    onSave: (CustomDockMode) -> Unit,
    onDelete: ((String) -> Unit)? = null
) {
    val isEditing = initialMode != null
    var nameDraft by remember(initialMode) {
        mutableStateOf(initialMode?.name ?: "")
    }
    var useEmojiBadge by remember(initialMode) {
        mutableStateOf(initialMode?.usesEmoji == true)
    }
    var selectedIconKey by remember(initialMode) {
        mutableStateOf(initialMode?.iconKey?.ifBlank { "star" } ?: "star")
    }
    var selectedEmoji by remember(initialMode) {
        mutableStateOf(initialMode?.emoji?.ifBlank { "🎮" } ?: "🎮")
    }
    var baseMode by remember(initialMode) {
        mutableStateOf(initialMode?.baseMode ?: currentConfig.mode)
    }
    var resolutionTier by remember(initialMode) {
        mutableStateOf(initialMode?.resolutionTier ?: currentConfig.resolutionTier)
    }
    var maxFps by remember(initialMode) {
        mutableIntStateOf(initialMode?.maxFps ?: currentConfig.maxFps)
    }
    var bitrateMbps by remember(initialMode) {
        mutableFloatStateOf(initialMode?.bitrateMbps ?: currentConfig.bitrateMbps)
    }
    var pinToDockDeck by remember(initialMode) {
        mutableStateOf(initialMode?.pinToDockDeck ?: true)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(
                    if (isEditing) R.string.custom_mode_edit_title else R.string.custom_mode_create_title
                )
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
                    value = nameDraft,
                    onValueChange = { nameDraft = it.take(24) },
                    label = { Text(stringResource(R.string.custom_mode_name_label)) },
                    placeholder = { Text(stringResource(R.string.custom_mode_name_placeholder)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_mode_name_input")
                )

                // Badge Type: Icon vs Emoji
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.custom_mode_badge_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = !useEmojiBadge,
                        onClick = { useEmojiBadge = false },
                        label = { Text(stringResource(R.string.custom_mode_badge_icon)) },
                        modifier = Modifier.testTag("custom_mode_badge_type_icon")
                    )
                    FilterChip(
                        selected = useEmojiBadge,
                        onClick = { useEmojiBadge = true },
                        label = { Text(stringResource(R.string.custom_mode_badge_emoji)) },
                        modifier = Modifier.testTag("custom_mode_badge_type_emoji")
                    )
                }

                if (!useEmojiBadge) {
                    val iconRows = CustomDockMode.CURATED_ICON_KEYS.chunked(6)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        iconRows.forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                rowItems.forEach { (key, label) ->
                                    val selected = selectedIconKey == key
                                    Surface(
                                        onClick = { selectedIconKey = key },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerHigh
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("custom_mode_icon_$key")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = resolveCustomModeIcon(key),
                                                contentDescription = label,
                                                tint = if (selected) {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val emojiRows = CustomDockMode.CURATED_EMOJIS.chunked(6)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        emojiRows.forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                rowItems.forEachIndexed { idx, emoji ->
                                    val selected = selectedEmoji == emoji
                                    Surface(
                                        onClick = { selectedEmoji = emoji },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerHigh
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("custom_mode_emoji_${emoji.hashCode()}_$idx")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(text = emoji, fontSize = 18.sp)
                                        }
                                    }
                                }
                            }
                        }
                        OutlinedTextField(
                            value = selectedEmoji,
                            onValueChange = { selectedEmoji = it.trim().take(4) },
                            label = { Text(stringResource(R.string.custom_mode_custom_emoji_label)) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("custom_mode_emoji_input")
                        )
                    }
                }

                // Base Mode
                Text(
                    text = stringResource(R.string.custom_mode_base_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RemoteMode.entries.forEach { mode ->
                        FilterChip(
                            selected = baseMode == mode,
                            onClick = { baseMode = mode },
                            label = { Text(mode.shortLabel, style = MonoTextStyle) },
                            modifier = Modifier.testTag("custom_mode_base_${mode.id}")
                        )
                    }
                }

                if (baseMode != RemoteMode.MIC_AUDIO) {
                    Text(
                        text = stringResource(R.string.stream_display_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ResolutionTier.entries.forEach { tier ->
                            FilterChip(
                                selected = resolutionTier == tier,
                                onClick = { resolutionTier = tier },
                                label = { Text(tier.labelFor(resolutionLabelStyle), style = MonoTextStyle) },
                                modifier = Modifier.testTag("custom_mode_res_${tier.id}")
                            )
                        }
                    }

                    Text(
                        text = stringResource(R.string.custom_fps_section),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StreamConfig.FPS_PRESETS.forEach { fps ->
                            FilterChip(
                                selected = maxFps == fps,
                                onClick = { maxFps = fps },
                                label = { Text(StreamConfig.formatFpsLabel(fps), style = MonoTextStyle) },
                                modifier = Modifier.testTag("custom_mode_fps_$fps")
                            )
                        }
                    }

                    Text(
                        text = stringResource(R.string.custom_bitrate_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(0f, 4f, 8f, 12f, 20f, 32f).forEach { mbps ->
                            val selected = if (mbps == 0f) bitrateMbps <= 0f else abs(bitrateMbps - mbps) < 0.25f
                            val label = if (mbps == 0f) {
                                stringResource(R.string.custom_bitrate_auto)
                            } else {
                                "${mbps.roundToInt()}M"
                            }
                            FilterChip(
                                selected = selected,
                                onClick = { bitrateMbps = mbps },
                                label = { Text(label, style = MonoTextStyle) },
                                modifier = Modifier.testTag("custom_mode_bitrate_${mbps.roundToInt()}")
                            )
                        }
                    }
                }

                // Pin to Dock Deck Toggle
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.custom_mode_pin_deck_title),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = stringResource(R.string.custom_mode_pin_deck_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = pinToDockDeck,
                            onCheckedChange = { pinToDockDeck = it },
                            modifier = Modifier.testTag("custom_mode_pin_deck_switch")
                        )
                    }
                }

                if (isEditing && initialMode != null && onDelete != null) {
                    Spacer(Modifier.height(2.dp))
                    TextButton(
                        onClick = {
                            onDelete(initialMode.id)
                            onDismiss()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("custom_mode_delete_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.custom_mode_delete),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = nameDraft.trim().take(24)
                    if (cleanName.isNotBlank()) {
                        val previewCfg = currentConfig.withDisplayGeometry(tier = resolutionTier)
                        val mode = CustomDockMode(
                            id = initialMode?.id ?: "cmode_${System.currentTimeMillis()}",
                            name = cleanName,
                            iconKey = selectedIconKey,
                            emoji = if (useEmojiBadge) selectedEmoji.trim().take(4) else "",
                            baseModeId = baseMode.id,
                            resolutionTierId = resolutionTier.id,
                            width = initialMode?.takeIf { it.isCustomResolution }?.width ?: previewCfg.width,
                            height = initialMode?.takeIf { it.isCustomResolution }?.height ?: previewCfg.height,
                            isCustomResolution = initialMode?.isCustomResolution ?: false,
                            dpi = initialMode?.dpi ?: currentConfig.dpi,
                            maxFps = maxFps,
                            bitrateMbps = bitrateMbps,
                            pinToDockDeck = pinToDockDeck
                        )
                        onSave(mode)
                        onDismiss()
                    }
                },
                enabled = nameDraft.trim().isNotBlank(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("custom_mode_save_button")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("custom_mode_cancel_button")
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
