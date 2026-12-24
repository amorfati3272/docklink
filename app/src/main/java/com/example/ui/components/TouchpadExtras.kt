package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.hid.HidKeyMap
import com.example.ui.theme.MonoTextStyle

/** Where the sticky Ctrl/Alt/Shift/Win modifier rail docks alongside the touchpad. */
enum class TouchpadModifierRailPosition(val label: String) {
    OFF("Mods Off"),
    LEFT("Mods L"),
    RIGHT("Mods R");

    fun next(): TouchpadModifierRailPosition = entries[(ordinal + 1) % entries.size]
}

/** Physical mouse button bar layout below the touchpad. */
enum class TouchpadButtonLayout(val label: String, val buttonCount: Int) {
    NONE("No Btns", 0),
    TWO("2 Btns", 2),
    THREE("3 Btns", 3);

    fun next(): TouchpadButtonLayout = when (this) {
        THREE -> TWO
        TWO -> NONE
        NONE -> THREE
    }
}

/**
 * Compact chip bar for touchpad mode tools:
 * Sticky Modifier Rail (Off / Left / Right), Numpad overlay toggle, and Button count (3 / 2 / 0).
 */
@Composable
fun TouchpadExtrasToolbarRow(
    modifierRailPos: TouchpadModifierRailPosition,
    onCycleModifierRailPos: () -> Unit,
    numpadVisible: Boolean,
    onToggleNumpad: () -> Unit,
    buttonLayout: TouchpadButtonLayout,
    onCycleButtonLayout: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilterChip(
            selected = modifierRailPos != TouchpadModifierRailPosition.OFF,
            onClick = onCycleModifierRailPos,
            label = {
                Text(
                    text = modifierRailPos.label,
                    style = MonoTextStyle,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            },
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
            ),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("touchpad_mods_rail_chip")
        )
        FilterChip(
            selected = numpadVisible,
            onClick = onToggleNumpad,
            label = {
                Text(
                    text = "Numpad",
                    style = MonoTextStyle,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            },
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
            ),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("touchpad_numpad_chip")
        )
        FilterChip(
            selected = buttonLayout != TouchpadButtonLayout.NONE,
            onClick = onCycleButtonLayout,
            label = {
                Text(
                    text = buttonLayout.label,
                    style = MonoTextStyle,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            },
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
            ),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("touchpad_buttons_count_chip")
        )
    }
}

/** Vertical edge-dockable sticky modifier rail (Ctrl / Alt / Shift / Win) for touchpad workflows. */
@Composable
fun TouchpadStickyModifierRail(
    ctrlHeld: Boolean,
    altHeld: Boolean,
    shiftHeld: Boolean,
    metaHeld: Boolean,
    onToggleCtrl: () -> Unit,
    onToggleAlt: () -> Unit,
    onToggleShift: () -> Unit,
    onToggleMeta: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val items = listOf(
        Triple("Ctrl", ctrlHeld, onToggleCtrl),
        Triple("Alt", altHeld, onToggleAlt),
        Triple("Shift", shiftHeld, onToggleShift),
        Triple("Win", metaHeld, onToggleMeta)
    )
    Column(
        modifier = modifier
            .width(56.dp)
            .fillMaxHeight()
            .testTag("touchpad_modifier_rail"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items.forEach { (label, active, onClick) ->
            Surface(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
                shape = RoundedCornerShape(14.dp),
                color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(
                    width = if (active) 2.dp else 1.dp,
                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("touchpad_mod_${label.lowercase()}")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = label,
                        style = MonoTextStyle,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

private data class NumpadKeySpec(
    val label: String,
    val hidUsage: Byte,
    val adbKey: Int,
    val weight: Float = 1f,
    val emphasized: Boolean = false
)

/** Clean M3 Numpad overlay designed to sit directly over the touchpad stage when toggled on. */
@Composable
fun TouchpadNumpadOverlay(
    onSendKey: (hidUsage: Byte, adbKey: Int) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val rows = listOf(
        listOf(
            NumpadKeySpec("Num", 0x53.toByte(), 143),
            NumpadKeySpec("/", 0x54.toByte(), 154),
            NumpadKeySpec("*", 0x55.toByte(), 155),
            NumpadKeySpec("-", 0x56.toByte(), 156)
        ),
        listOf(
            NumpadKeySpec("7", 0x5F.toByte(), 151),
            NumpadKeySpec("8", 0x60.toByte(), 152),
            NumpadKeySpec("9", 0x61.toByte(), 153),
            NumpadKeySpec("+", 0x57.toByte(), 157)
        ),
        listOf(
            NumpadKeySpec("4", 0x5C.toByte(), 148),
            NumpadKeySpec("5", 0x5D.toByte(), 149),
            NumpadKeySpec("6", 0x5E.toByte(), 150),
            NumpadKeySpec("Bksp", HidKeyMap.KEY_BACKSPACE, 67)
        ),
        listOf(
            NumpadKeySpec("1", 0x59.toByte(), 145),
            NumpadKeySpec("2", 0x5A.toByte(), 146),
            NumpadKeySpec("3", 0x5B.toByte(), 147),
            NumpadKeySpec("Enter", 0x58.toByte(), 160, emphasized = true)
        ),
        listOf(
            NumpadKeySpec("0", 0x62.toByte(), 144, weight = 2f),
            NumpadKeySpec(".", 0x63.toByte(), 158),
            NumpadKeySpec("Hide", 0.toByte(), -1)
        )
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxSize()
            .testTag("touchpad_numpad_overlay")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.92f))
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            rows.forEach { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    row.forEach { key ->
                        val isHide = key.adbKey == -1
                        Surface(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (isHide) onClose() else onSendKey(key.hidUsage, key.adbKey)
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = when {
                                key.emphasized -> MaterialTheme.colorScheme.primaryContainer
                                isHide -> MaterialTheme.colorScheme.secondaryContainer
                                else -> MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            border = BorderStroke(
                                1.dp,
                                if (key.emphasized) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .weight(key.weight)
                                .fillMaxHeight()
                                .heightIn(min = 48.dp)
                                .testTag("numpad_key_${key.label.lowercase()}")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = key.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = if (key.emphasized || isHide) FontWeight.Bold else FontWeight.SemiBold,
                                    color = when {
                                        key.emphasized -> MaterialTheme.colorScheme.onPrimaryContainer
                                        isHide -> MaterialTheme.colorScheme.onSecondaryContainer
                                        else -> MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
