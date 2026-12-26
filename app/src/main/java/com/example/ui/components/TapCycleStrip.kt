package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties

/**
 * Single option shown in a long-press scrollable quick-picker strip.
 */
data class StripChoice(
    val id: String,
    val label: String,
    val selected: Boolean,
    val icon: ImageVector? = null,
    val iconOnly: Boolean = false,
    val onSelect: () -> Unit
)

/**
 * Floating horizontally scrollable chip strip anchored near a tap-to-cycle control.
 */
@Composable
fun ScrollableStripPopup(
    expanded: Boolean,
    choices: List<StripChoice>,
    onDismiss: () -> Unit,
    offset: IntOffset = IntOffset(0, 12),
    alignment: Alignment = Alignment.TopCenter
) {
    if (!expanded || choices.isEmpty()) return
    Popup(
        alignment = alignment,
        offset = offset,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            tonalElevation = 6.dp,
            shadowElevation = 8.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .widthIn(max = 320.dp)
                .testTag("long_press_scrollable_strip")
        ) {
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                choices.forEach { choice ->
                    val showIconOnly = choice.iconOnly && choice.icon != null
                    Surface(
                        onClick = {
                            onDismiss()
                            choice.onSelect()
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = if (choice.selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            width = if (choice.selected) 1.5.dp else 1.dp,
                            color = if (choice.selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .widthIn(min = 48.dp)
                            .testTag("strip_choice_${choice.id}")
                    ) {
                        if (showIconOnly) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    imageVector = choice.icon,
                                    contentDescription = choice.label,
                                    tint = if (choice.selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (choice.icon != null) {
                                    Icon(
                                        imageVector = choice.icon,
                                        contentDescription = null,
                                        tint = if (choice.selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = choice.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (choice.selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (choice.selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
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
    }
}

/**
 * Surface wrapper that supports quick tap-to-cycle AND long-press to reveal a scrollable strip.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TapCycleStripSurface(
    shape: Shape,
    color: Color,
    border: BorderStroke,
    stripChoices: List<StripChoice>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    popupOffset: IntOffset = IntOffset(0, 12),
    popupAlignment: Alignment = Alignment.TopCenter,
    fillSurfaceWidth: Boolean = false,
    content: @Composable () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    var stripOpen by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        Surface(
            shape = shape,
            color = color,
            border = border,
            modifier = (if (fillSurfaceWidth) Modifier.fillMaxWidth() else Modifier)
                .clip(shape)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = if (stripChoices.isNotEmpty()) {
                        {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            stripOpen = true
                        }
                    } else null
                )
        ) {
            content()
        }
        ScrollableStripPopup(
            expanded = stripOpen,
            choices = stripChoices,
            onDismiss = { stripOpen = false },
            offset = popupOffset,
            alignment = popupAlignment
        )
    }
}
