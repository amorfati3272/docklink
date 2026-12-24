package com.example.ui.components.settings

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppAccentPreset
import com.example.data.AppThemeMode
import com.example.data.DeckHeroBannerStyle
import com.example.data.DockDeckId
import com.example.data.DockDeckLayoutStyle
import com.example.data.DockLayoutProfileConfig
import com.example.data.DockSettings
import com.example.data.DockTileCustomConfig
import com.example.data.DockTileOrientation
import com.example.data.FreeformDockDeck
import com.example.ui.components.MachinedCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SettingToggleChip
import com.example.ui.icons.filled.AutoAwesome
import com.example.ui.icons.filled.GridView
import com.example.ui.icons.filled.Palette
import com.example.ui.icons.filled.SwapVert
import com.example.ui.icons.filled.Tune
import com.example.ui.icons.filled.ViewCarousel
import com.example.ui.theme.accentPreviewColor

@Composable
internal fun SettingsAppearanceCard(
    settings: DockSettings,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSetAccentPreset: (AppAccentPreset) -> Unit,
    onSetUseDynamicColor: (Boolean) -> Unit
) {
    MachinedCard {
        SectionHeader(
            title = "Appearance & Theme",
            icon = Icons.Filled.Palette
        )
        Spacer(Modifier.height(10.dp))

        Text(
            text = "Theme Mode",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AppThemeMode.entries.forEach { mode ->
                FilterChip(
                    selected = settings.themeMode == mode,
                    onClick = { onSetThemeMode(mode) },
                    label = { Text(mode.label, maxLines = 1, softWrap = false) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("theme_mode_chip_${mode.id}")
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Text(
            text = "Accent Color",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppAccentPreset.entries.forEach { preset ->
                val swatch = accentPreviewColor(preset)
                val selected = !settings.useDynamicColor && settings.accentPreset == preset
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(swatch)
                        .clickable {
                            if (settings.useDynamicColor) onSetUseDynamicColor(false)
                            onSetAccentPreset(preset)
                        }
                        .testTag("accent_swatch_${preset.id}")
                ) {
                    if (selected) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.32f),
                            border = BorderStroke(2.dp, Color.White),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = "${preset.label} accent selected",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Spacer(Modifier.height(10.dp))
            SettingToggleChip(
                label = "Material You Dynamic Color",
                selected = settings.useDynamicColor,
                onToggle = onSetUseDynamicColor,
                testTag = "settings_dynamic_color_switch"
            )
        }
    }
}

@Composable
internal fun SettingsDecksCard(
    settings: DockSettings,
    editingProfileStyle: DockDeckLayoutStyle,
    editingProfile: DockLayoutProfileConfig,
    onSelectEditingProfileStyle: (DockDeckLayoutStyle) -> Unit,
    onSetDeckLayoutStyle: (DockDeckLayoutStyle) -> Unit,
    onSetDeckHeroBannerStyle: (DeckHeroBannerStyle) -> Unit,
    onLaunchMultiPhotoPicker: () -> Unit,
    onClearCustomHeroBanner: () -> Unit,
    onSetShowLinkDeck: (DockDeckLayoutStyle, Boolean) -> Unit,
    onSetShowControlDeck: (DockDeckLayoutStyle, Boolean) -> Unit,
    onSetShowStreamDeck: (DockDeckLayoutStyle, Boolean) -> Unit,
    onSetShowTerminalDeck: (DockDeckLayoutStyle, Boolean) -> Unit,
    onSetShowAppsDeck: (DockDeckLayoutStyle, Boolean) -> Unit,
    onCycleTileOrientation: (DockDeckId) -> Unit,
    onCustomizeTile: (DockDeckId) -> Unit,
    onMoveDeckOrder: (DockDeckLayoutStyle, DockDeckId, Int) -> Unit,
    onOpenWidgetStore: () -> Unit,
    onOpenNewFreeform: () -> Unit,
    onEditFreeform: (FreeformDockDeck) -> Unit,
    onSetFreeformDeckVisible: (DockDeckLayoutStyle, String, Boolean) -> Unit,
    onMoveFreeformDeck: (DockDeckLayoutStyle, String, Int) -> Unit,
    onDeleteFreeformDeck: (DockDeckLayoutStyle, String) -> Unit
) {
    val showBannerSelector = settings.dockDeckLayoutStyle != DockDeckLayoutStyle.COMPACT_GRID

    MachinedCard {
        SectionHeader(
            title = "Dock Decks & Banners",
            icon = Icons.Filled.Tune
        )
        Spacer(Modifier.height(8.dp))

        Text(
            text = "Dock Deck Layout",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = settings.dockDeckLayoutStyle.description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DockDeckLayoutStyle.entries.forEach { style ->
                FilterChip(
                    selected = settings.dockDeckLayoutStyle == style,
                    onClick = {
                        onSelectEditingProfileStyle(style)
                        onSetDeckLayoutStyle(style)
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (style == DockDeckLayoutStyle.CLASSIC_BANNERS) {
                                Icons.Filled.ViewCarousel
                            } else {
                                Icons.Filled.GridView
                            },
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text(style.label, maxLines = 1, softWrap = false) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_dock_layout_${style.id}")
                )
            }
        }

        // Hero Banner selector is hidden when Touch Grid (COMPACT_GRID) is active
        AnimatedVisibility(visible = showBannerSelector) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(10.dp))

                DeckHeroBannerPickerSection(
                    selectedStyle = settings.deckHeroBannerStyle,
                    customHeroBannerPaths = settings.resolvedCustomHeroBannerPaths(),
                    onSelectStyle = onSetDeckHeroBannerStyle,
                    onLaunchMultiPhotoPicker = onLaunchMultiPhotoPicker,
                    onClearCustomPhotos = onClearCustomHeroBanner
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(10.dp))

        Text(
            text = "Customize Profile Decks (${editingProfileStyle.label})",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "Classic Banners and Touch Grid each store separate visibility, ordering, and widgets.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DockDeckLayoutStyle.entries.forEach { style ->
                FilterChip(
                    selected = editingProfileStyle == style,
                    onClick = { onSelectEditingProfileStyle(style) },
                    label = { Text("${style.label} Profile", maxLines = 1, softWrap = false) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_profile_scope_${style.id}")
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Text(
            text = "Visible Dock Decks & Order",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = if (editingProfileStyle == DockDeckLayoutStyle.COMPACT_GRID) {
                "Long-press a grid tile on Dock or adjust your Touch Grid profile below."
            } else {
                "Long-press a banner on Dock or adjust your Classic Banners profile below."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        val orderedDecks = remember(editingProfile.deckOrder) {
            DockDeckId.normalizeOrder(editingProfile.deckOrder)
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            orderedDecks.forEachIndexed { idx, deckId ->
                val isShown = editingProfile.isDeckVisible(deckId)
                val onToggle: (Boolean) -> Unit = when (deckId) {
                    DockDeckId.LINK -> { v -> onSetShowLinkDeck(editingProfileStyle, v) }
                    DockDeckId.CONTROL -> { v -> onSetShowControlDeck(editingProfileStyle, v) }
                    DockDeckId.STREAM -> { v -> onSetShowStreamDeck(editingProfileStyle, v) }
                    DockDeckId.TERMINAL -> { v -> onSetShowTerminalDeck(editingProfileStyle, v) }
                    DockDeckId.APPS -> { v -> onSetShowAppsDeck(editingProfileStyle, v) }
                }
                val tileConfig = settings.dockTileConfigs[deckId.id] ?: DockTileCustomConfig(
                    orientation = if (deckId.id in settings.dockExpandedDeckIds) {
                        DockTileOrientation.HORIZONTAL
                    } else {
                        DockTileOrientation.COMPACT
                    }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    SettingToggleChip(
                        label = deckId.label,
                        selected = isShown,
                        onToggle = onToggle,
                        testTag = "settings_show_${deckId.id}_deck_chip"
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (editingProfileStyle == DockDeckLayoutStyle.COMPACT_GRID) {
                            IconButton(
                                onClick = { onCycleTileOrientation(deckId) },
                                enabled = isShown,
                                modifier = Modifier.testTag("settings_expand_deck_${deckId.id}")
                            ) {
                                Icon(
                                    imageVector = when (tileConfig.orientation) {
                                        DockTileOrientation.COMPACT -> Icons.Filled.GridView
                                        DockTileOrientation.HORIZONTAL -> Icons.Filled.ViewCarousel
                                        DockTileOrientation.VERTICAL -> Icons.Filled.SwapVert
                                    },
                                    contentDescription = "Cycle ${deckId.label} layout (${tileConfig.orientation.label})",
                                    tint = if (tileConfig.orientation != DockTileOrientation.COMPACT) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            IconButton(
                                onClick = { onCustomizeTile(deckId) },
                                enabled = isShown,
                                modifier = Modifier.testTag("settings_customize_tile_${deckId.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = "Customize ${deckId.label} grid widget",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = { onMoveDeckOrder(editingProfileStyle, deckId, -1) },
                            enabled = idx > 0,
                            modifier = Modifier.testTag("settings_move_deck_up_${deckId.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.KeyboardArrowUp,
                                contentDescription = "Move ${deckId.label} up",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = { onMoveDeckOrder(editingProfileStyle, deckId, 1) },
                            enabled = idx < orderedDecks.lastIndex,
                            modifier = Modifier.testTag("settings_move_deck_down_${deckId.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.KeyboardArrowDown,
                                contentDescription = "Move ${deckId.label} down",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Widgets & Freeform (${editingProfile.freeformDecks.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Open Widget Store or create custom banners & grid tiles for ${editingProfileStyle.label}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilledTonalButton(
                    onClick = onOpenWidgetStore,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_open_widget_store_btn")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Store", maxLines = 1, softWrap = false)
                }
                OutlinedButton(
                    onClick = onOpenNewFreeform,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_add_freeform_deck_btn")
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New", maxLines = 1, softWrap = false)
                }
            }
        }

        if (editingProfile.freeformDecks.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                editingProfile.freeformDecks.forEachIndexed { idx, ffDeck ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = ffDeck.title + if (!ffDeck.isVisible) " (Hidden)" else "",
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${ffDeck.feature.label} · ${ffDeck.orientation.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (!ffDeck.isVisible) {
                                TextButton(
                                    onClick = { onSetFreeformDeckVisible(editingProfileStyle, ffDeck.id, true) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Show")
                                }
                            }
                            IconButton(
                                onClick = { onMoveFreeformDeck(editingProfileStyle, ffDeck.id, -1) },
                                enabled = idx > 0
                            ) {
                                Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Move ${ffDeck.title} up", modifier = Modifier.size(20.dp))
                            }
                            IconButton(
                                onClick = { onMoveFreeformDeck(editingProfileStyle, ffDeck.id, 1) },
                                enabled = idx < editingProfile.freeformDecks.lastIndex
                            ) {
                                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Move ${ffDeck.title} down", modifier = Modifier.size(20.dp))
                            }
                            IconButton(onClick = { onEditFreeform(ffDeck) }) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit ${ffDeck.title}", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onDeleteFreeformDeck(editingProfileStyle, ffDeck.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete ${ffDeck.title}", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
