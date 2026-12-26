package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DockDeckId
import com.example.data.DockDeckLayoutStyle
import com.example.data.DockTileOrientation
import com.example.data.DockTileWidgetStyle
import com.example.data.FreeformDeckFeature
import com.example.ui.icons.filled.Apps
import com.example.data.FreeformDockDeck
import com.example.data.LinkQuickToggleOption
import com.example.ui.icons.filled.AutoAwesome
import com.example.ui.icons.filled.Cast
import com.example.ui.icons.filled.Link
import com.example.ui.icons.filled.Memory
import com.example.ui.icons.filled.MusicNote
import com.example.ui.icons.filled.Terminal
import com.example.ui.icons.filled.ToggleOn
import com.example.ui.icons.filled.TouchApp
import com.example.ui.icons.filled.BatterySaver
import com.example.ui.icons.filled.BrightnessHigh
import com.example.ui.icons.filled.PowerSettingsNew
import com.example.ui.icons.filled.Tune

private data class DockStoreTemplate(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val buildDeck: (DockDeckLayoutStyle) -> FreeformDockDeck
)

private val DOCK_WIDGET_TEMPLATES = listOf(
    DockStoreTemplate(
        id = "media_remote",
        title = "Media Remote Bar",
        subtitle = "Prev / Play-Pause / Next + mute volume control",
        icon = Icons.Filled.MusicNote,
        buildDeck = { style ->
            FreeformDockDeck(
                id = "ff_media_${System.currentTimeMillis()}",
                title = "Media Remote",
                subtitle = "Prev · Play/Pause · Next",
                feature = FreeformDeckFeature.MEDIA_DECK,
                actionKey = "play_pause",
                tapToChangeEnabled = style == DockDeckLayoutStyle.CLASSIC_BANNERS,
                orientation = DockTileOrientation.HORIZONTAL,
                widgetStyle = DockTileWidgetStyle.MEDIA_CONTROLS,
                accentKey = "primary",
                isVisible = true
            )
        }
    ),
    DockStoreTemplate(
        id = "quick_toggles",
        title = "Quick Toggles Grid",
        subtitle = "One-tap Mute, Dark Mode, Wi-Fi, Bluetooth & Rotate",
        icon = Icons.Filled.ToggleOn,
        buildDeck = { style ->
            FreeformDockDeck(
                id = "ff_toggles_${System.currentTimeMillis()}",
                title = "Quick Toggles",
                subtitle = "Mute · Dark · Wi-Fi · BT",
                feature = FreeformDeckFeature.QUICK_TOGGLE,
                actionKey = LinkQuickToggleOption.DARK_MODE.id,
                tapToChangeEnabled = style == DockDeckLayoutStyle.CLASSIC_BANNERS,
                orientation = DockTileOrientation.HORIZONTAL,
                widgetStyle = DockTileWidgetStyle.QUICK_TOGGLES,
                quickToggleIds = listOf(
                    LinkQuickToggleOption.MUTE.id,
                    LinkQuickToggleOption.DARK_MODE.id,
                    LinkQuickToggleOption.WIFI.id,
                    LinkQuickToggleOption.BLUETOOTH.id
                ),
                accentKey = "secondary",
                isVisible = true
            )
        }
    ),
    DockStoreTemplate(
        id = "hardware_monitor",
        title = "Hardware Monitor",
        subtitle = "Live Battery, Thermal °C, RAM & Link telemetry",
        icon = Icons.Filled.Memory,
        buildDeck = {
            FreeformDockDeck(
                id = "ff_hw_${System.currentTimeMillis()}",
                title = "Hardware Monitor",
                subtitle = "Battery · Temp · RAM telemetry",
                feature = FreeformDeckFeature.HARDWARE_MONITOR,
                actionKey = "refresh_stats",
                tapToChangeEnabled = true,
                orientation = DockTileOrientation.HORIZONTAL,
                widgetStyle = DockTileWidgetStyle.HARDWARE_MONITOR,
                accentKey = "tertiary",
                isVisible = true
            )
        }
    ),
    DockStoreTemplate(
        id = "volume_brightness",
        title = "Volume & Brightness",
        subtitle = "Level sliders for Media volume & display brightness",
        icon = Icons.Filled.Tune,
        buildDeck = {
            FreeformDockDeck(
                id = "ff_sliders_${System.currentTimeMillis()}",
                title = "Level Sliders",
                subtitle = "Media volume & brightness",
                feature = FreeformDeckFeature.MEDIA_DECK,
                actionKey = "play_pause",
                tapToChangeEnabled = false,
                orientation = DockTileOrientation.HORIZONTAL,
                widgetStyle = DockTileWidgetStyle.SLIDERS_MIX,
                accentKey = "secondary",
                isVisible = true
            )
        }
    ),
    DockStoreTemplate(
        id = "power_device",
        title = "Power & Lock Deck",
        subtitle = "Battery level, Battery Saver toggle, Screenshot & Screen Lock",
        icon = Icons.Filled.BatterySaver,
        buildDeck = {
            FreeformDockDeck(
                id = "ff_power_${System.currentTimeMillis()}",
                title = "Power & Lock",
                subtitle = "Battery Saver · Capture · Lock",
                feature = FreeformDeckFeature.LINK_JUMP,
                actionKey = "battery_saver",
                tapToChangeEnabled = true,
                orientation = DockTileOrientation.HORIZONTAL,
                widgetStyle = DockTileWidgetStyle.POWER_DEVICE,
                accentKey = "tertiary",
                isVisible = true
            )
        }
    ),
    DockStoreTemplate(
        id = "display_shortcuts",
        title = "Display & Rotate",
        subtitle = "Dark Mode, Night Light, Auto Brightness & Rotation",
        icon = Icons.Filled.BrightnessHigh,
        buildDeck = {
            FreeformDockDeck(
                id = "ff_display_${System.currentTimeMillis()}",
                title = "Display Deck",
                subtitle = "Dark · Night · Auto Bright · Rotate",
                feature = FreeformDeckFeature.QUICK_TOGGLE,
                actionKey = LinkQuickToggleOption.DARK_MODE.id,
                tapToChangeEnabled = false,
                orientation = DockTileOrientation.HORIZONTAL,
                widgetStyle = DockTileWidgetStyle.DISPLAY_SHORTCUTS,
                accentKey = "primary",
                isVisible = true
            )
        }
    ),
    DockStoreTemplate(
        id = "wake_status",
        title = "Home PC & WoL",
        subtitle = "Wake your desktop PC or check Home Server status",
        icon = Icons.Filled.PowerSettingsNew,
        buildDeck = {
            FreeformDockDeck(
                id = "ff_wake_${System.currentTimeMillis()}",
                title = "Home PC",
                subtitle = "Wake-on-LAN & Server Monitor",
                feature = FreeformDeckFeature.LINK_JUMP,
                actionKey = "wake_pc",
                tapToChangeEnabled = true,
                orientation = DockTileOrientation.COMPACT,
                widgetStyle = DockTileWidgetStyle.ACTIONS_PAD,
                accentKey = "secondary",
                isVisible = true
            )
        }
    ),
    DockStoreTemplate(
        id = "control_quickpad",
        title = "Control QuickPad",
        subtitle = "Jump straight into Trackpad, Mouse, Gamepad or Keyboard",
        icon = Icons.Filled.TouchApp,
        buildDeck = {
            FreeformDockDeck(
                id = "ff_ctrl_${System.currentTimeMillis()}",
                title = "Control Pad",
                subtitle = "Trackpad · Gamepad · Keyboard",
                feature = FreeformDeckFeature.CONTROL_SHORTCUT,
                actionKey = "gamepad",
                tapToChangeEnabled = true,
                orientation = DockTileOrientation.COMPACT,
                widgetStyle = DockTileWidgetStyle.ACTIONS_PAD,
                accentKey = "secondary",
                isVisible = true
            )
        }
    ),
    DockStoreTemplate(
        id = "stream_launcher",
        title = "Stream Quick Launch",
        subtitle = "One-tap Mirror, Virtual Display, Moonlight or VNC",
        icon = Icons.Filled.Cast,
        buildDeck = {
            FreeformDockDeck(
                id = "ff_stream_${System.currentTimeMillis()}",
                title = "Stream Preset",
                subtitle = "Virtual Display · Mirror · PC",
                feature = FreeformDeckFeature.STREAM_SHORTCUT,
                actionKey = "virtual_display",
                tapToChangeEnabled = true,
                orientation = DockTileOrientation.COMPACT,
                widgetStyle = DockTileWidgetStyle.ACTIONS_PAD,
                accentKey = "primary",
                isVisible = true
            )
        }
    ),
    DockStoreTemplate(
        id = "adb_runner",
        title = "ADB Command Runner",
        subtitle = "Quick shell triggers (sysprop, battery dump, logcat)",
        icon = Icons.Filled.Terminal,
        buildDeck = {
            FreeformDockDeck(
                id = "ff_term_${System.currentTimeMillis()}",
                title = "ADB Commands",
                subtitle = "Quick shell diagnostics",
                feature = FreeformDeckFeature.TERMINAL_ACTION,
                actionKey = "open_console",
                tapToChangeEnabled = true,
                orientation = DockTileOrientation.COMPACT,
                widgetStyle = DockTileWidgetStyle.ACTIONS_PAD,
                accentKey = "tertiary",
                isVisible = true
            )
        }
    ),
    DockStoreTemplate(
        id = "cast_controller",
        title = "Cast & Web Caster",
        subtitle = "Toggle Cast Receiver, open Stage, launch Web Caster & control playback",
        icon = Icons.Filled.Cast,
        buildDeck = { style ->
            FreeformDockDeck(
                id = "ff_cast_${System.currentTimeMillis()}",
                title = "Cast & Web Caster",
                subtitle = "Receiver · Stage · Web Caster",
                feature = FreeformDeckFeature.CAST_CONTROL,
                actionKey = "open_stage",
                tapToChangeEnabled = style == DockDeckLayoutStyle.CLASSIC_BANNERS,
                orientation = DockTileOrientation.HORIZONTAL,
                widgetStyle = DockTileWidgetStyle.CAST_CONTROLS,
                accentKey = "secondary",
                isVisible = true
            )
        }
    )
)

private fun iconForBuiltInDeck(deckId: DockDeckId): ImageVector = when (deckId) {
    DockDeckId.LINK -> Icons.Filled.Link
    DockDeckId.CONTROL -> Icons.Filled.TouchApp
    DockDeckId.STREAM -> Icons.Filled.Cast
    DockDeckId.TERMINAL -> Icons.Filled.Terminal
    DockDeckId.APPS -> Icons.Filled.Apps
}

/**
 * Widget & Deck Store opened from the in-grid `+` button (or Settings) to add
 * built-in Dock Decks, curated widget templates, or custom Freeform Decks into the active profile.
 */
@Composable
fun DockWidgetStoreDialog(
    profileLabel: String,
    layoutStyle: DockDeckLayoutStyle,
    hiddenDecks: List<DockDeckId>,
    hiddenFreeformDecks: List<FreeformDockDeck>,
    onAddBuiltInDeck: (DockDeckId) -> Unit,
    onRestoreFreeformDeck: (String) -> Unit,
    onAddTemplateDeck: (FreeformDockDeck) -> Unit,
    onOpenCustomBuilder: () -> Unit,
    onDismiss: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val visibleSet = remember(hiddenDecks) {
        DockDeckId.entries.filterNot { it in hiddenDecks }.toSet()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Widget & Deck Store",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Adding to $profileLabel profile",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Built-in Dock Decks",
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.primary
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DockDeckId.entries.forEach { deckId ->
                        val isAdded = deckId in visibleSet
                        StoreRowCard(
                            icon = iconForBuiltInDeck(deckId),
                            title = deckId.label,
                            subtitle = if (isAdded) "Currently on Dock" else "Core Dock Deck",
                            added = isAdded,
                            buttonTestTag = "widget_store_builtin_${deckId.id}",
                            onAction = { onAddBuiltInDeck(deckId) }
                        )
                    }
                }

                if (hiddenFreeformDecks.isNotEmpty()) {
                    HorizontalDivider(color = scheme.outlineVariant)
                    Text(
                        text = "Hidden Custom Widgets",
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.primary
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        hiddenFreeformDecks.forEach { deck ->
                            StoreRowCard(
                                icon = iconForFreeformFeature(deck.feature),
                                title = deck.title,
                                subtitle = deck.feature.label,
                                added = false,
                                buttonTestTag = "widget_store_restore_${deck.id}",
                                onAction = { onRestoreFreeformDeck(deck.id) }
                            )
                        }
                    }
                }

                HorizontalDivider(color = scheme.outlineVariant)

                Text(
                    text = "Widget Presets",
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.primary
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DOCK_WIDGET_TEMPLATES.forEach { template ->
                        StoreRowCard(
                            icon = template.icon,
                            title = template.title,
                            subtitle = template.subtitle,
                            added = false,
                            buttonTestTag = "widget_store_template_${template.id}",
                            onAction = {
                                onAddTemplateDeck(template.buildDeck(layoutStyle))
                                onDismiss()
                            }
                        )
                    }
                }

                HorizontalDivider(color = scheme.outlineVariant)

                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenCustomBuilder()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("widget_store_custom_builder_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Custom Freeform Builder", fontWeight = FontWeight.SemiBold)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("widget_store_close_btn")
            ) {
                Text("Done")
            }
        }
    )
}

@Composable
private fun StoreRowCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    added: Boolean,
    buttonTestTag: String,
    onAction: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = scheme.surfaceContainerHigh,
        border = BorderStroke(
            1.dp,
            if (added) scheme.secondary.copy(alpha = 0.4f) else scheme.outlineVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(
                        color = if (added) scheme.secondaryContainer else scheme.primaryContainer,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (added) scheme.onSecondaryContainer else scheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (added) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = scheme.secondaryContainer,
                    modifier = Modifier.testTag(buttonTestTag)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "Added",
                            tint = scheme.onSecondaryContainer,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "On Dock",
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.onSecondaryContainer,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            } else {
                FilledTonalButton(
                    onClick = onAction,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag(buttonTestTag)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Add $title",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Add", maxLines = 1, softWrap = false)
                }
            }
        }
    }
}
