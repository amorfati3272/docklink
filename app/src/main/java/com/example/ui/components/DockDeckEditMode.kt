package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DockDeckId
import com.example.data.DockTileOrientation
import com.example.data.FreeformDockDeck
import com.example.ui.icons.filled.AutoAwesome
import com.example.ui.icons.filled.GridView
import com.example.ui.icons.filled.Remove
import com.example.ui.icons.filled.SwapVert
import com.example.ui.icons.filled.ViewCarousel

private val EditChromeEase = CubicBezierEasing(0.2f, 0f, 0f, 1f)

private val editBarEnter =
    expandVertically(
        animationSpec = tween(durationMillis = 260, easing = EditChromeEase),
        expandFrom = Alignment.Top
    ) + fadeIn(
        animationSpec = tween(durationMillis = 220, delayMillis = 40, easing = EditChromeEase)
    )

private val editBarExit =
    shrinkVertically(
        animationSpec = tween(durationMillis = 220, easing = EditChromeEase),
        shrinkTowards = Alignment.Top
    ) + fadeOut(
        animationSpec = tween(durationMillis = 150, easing = EditChromeEase)
    )

/**
 * Compact "+ Widget Store" & restore strip shown exclusively while editing decks.
 */
@Composable
fun DockGridEditRestoreStrip(
    hiddenDecks: List<DockDeckId>,
    hiddenFreeformDecks: List<FreeformDockDeck> = emptyList(),
    onRestoreDeck: (DockDeckId) -> Unit,
    onRestoreFreeformDeck: (String) -> Unit = {},
    onOpenWidgetStore: () -> Unit = {},
    onAddFreeformDeck: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .testTag("dock_deck_edit_toolbar"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AssistChip(
            onClick = onOpenWidgetStore,
            leadingIcon = {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            },
            label = { Text("Widget Store", maxLines = 1, softWrap = false) },
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("dock_edit_open_store_chip")
        )
        AssistChip(
            onClick = onAddFreeformDeck,
            leadingIcon = {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
            },
            label = { Text("Custom Deck", maxLines = 1, softWrap = false) },
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("dock_edit_add_freeform_chip")
        )
        hiddenDecks.forEach { deckId ->
            AssistChip(
                onClick = { onRestoreDeck(deckId) },
                leadingIcon = {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                label = { Text("Add ${deckId.label.removeSuffix(" Deck")}", maxLines = 1, softWrap = false) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("dock_edit_restore_${deckId.id}")
            )
        }
        hiddenFreeformDecks.forEach { deck ->
            AssistChip(
                onClick = { onRestoreFreeformDeck(deck.id) },
                leadingIcon = {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                label = { Text(deck.title, maxLines = 1, softWrap = false) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("dock_edit_restore_freeform_${deck.id}")
            )
        }
    }
}

/**
 * In-grid / in-banner `+ Add Widget` tile shown while editing Dock decks,
 * opening the Widget & Deck Store directly from the grid or banner list.
 */
@Composable
fun DockAddWidgetTileCard(
    compactTile: Boolean,
    title: String = "Add Widget",
    subtitle: String = "Built-in decks, custom widgets & freeform",
    onClick: () -> Unit,
    testTagName: String = "dock_grid_add_widget_tile",
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = scheme.surfaceContainerLow,
        border = BorderStroke(1.5.dp, scheme.primary.copy(alpha = 0.42f)),
        modifier = modifier
            .heightIn(min = if (compactTile) 118.dp else 88.dp)
            .testTag(testTagName)
    ) {
        if (compactTile) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(scheme.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = title,
                        tint = scheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Open Widget Store",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(scheme.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = title,
                        tint = scheme.onPrimaryContainer,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = scheme.primaryContainer
                ) {
                    Text(
                        text = "Store",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = scheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

/**
 * Wraps any Dock Touch Grid tile or Classic Banner in smooth Deck edit chrome
 * when [isEditing] is active: no jiggle, smooth height/fade bar transitions, Remove button,
 * Move arrows, optional Orientation cycle (`Compact` -> `Horizontal` -> `Vertical`), and Customize action.
 */
@Composable
fun EditableDockDeckWrapper(
    deckKey: String,
    label: String,
    isEditing: Boolean,
    canMoveEarlier: Boolean,
    canMoveLater: Boolean,
    orientation: DockTileOrientation,
    showResizeControl: Boolean = true,
    onRemove: () -> Unit,
    onMoveEarlier: () -> Unit,
    onMoveLater: () -> Unit,
    onCycleOrientation: () -> Unit,
    onConfigure: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val useCompactChrome = showResizeControl && !orientation.isFullWidth
    val orientationIcon = when (orientation) {
        DockTileOrientation.COMPACT -> Icons.Filled.GridView
        DockTileOrientation.HORIZONTAL -> Icons.Filled.ViewCarousel
        DockTileOrientation.VERTICAL -> Icons.Filled.SwapVert
    }

    Column(
        modifier = modifier.animateContentSize(animationSpec = DockMotion.sizeSpring),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        AnimatedVisibility(
            visible = isEditing,
            enter = editBarEnter,
            exit = editBarExit
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dock_edit_controls_$deckKey")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = onRemove,
                        modifier = Modifier.testTag("dock_edit_remove_$deckKey")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .background(MaterialTheme.colorScheme.errorContainer, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Remove,
                                contentDescription = "Remove $label",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    if (useCompactChrome) {
                        IconButton(
                            onClick = onCycleOrientation,
                            modifier = Modifier.testTag("dock_edit_expand_$deckKey")
                        ) {
                            Icon(
                                imageVector = orientationIcon,
                                contentDescription = "Cycle $label layout (${orientation.label})",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(0.dp)
                        ) {
                            IconButton(
                                onClick = onMoveEarlier,
                                enabled = canMoveEarlier,
                                modifier = Modifier.testTag("dock_edit_move_up_$deckKey")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.KeyboardArrowUp,
                                    contentDescription = "Move $label earlier",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = onMoveLater,
                                enabled = canMoveLater,
                                modifier = Modifier.testTag("dock_edit_move_down_$deckKey")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.KeyboardArrowDown,
                                    contentDescription = "Move $label later",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            if (showResizeControl) {
                                IconButton(
                                    onClick = onCycleOrientation,
                                    modifier = Modifier.testTag("dock_edit_expand_$deckKey")
                                ) {
                                    Icon(
                                        imageVector = orientationIcon,
                                        contentDescription = "Cycle $label layout (${orientation.label})",
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = onConfigure,
                                modifier = Modifier.testTag("dock_edit_configure_$deckKey")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = "Customize $label widget",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        content()

        AnimatedVisibility(
            visible = isEditing && useCompactChrome,
            enter = editBarEnter,
            exit = editBarExit
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    IconButton(
                        onClick = onMoveEarlier,
                        enabled = canMoveEarlier,
                        modifier = Modifier.testTag("dock_edit_move_up_$deckKey")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowUp,
                            contentDescription = "Move $label earlier",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onMoveLater,
                        enabled = canMoveLater,
                        modifier = Modifier.testTag("dock_edit_move_down_$deckKey")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = "Move $label later",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onConfigure,
                        modifier = Modifier.testTag("dock_edit_configure_$deckKey")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "Customize $label widget",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
