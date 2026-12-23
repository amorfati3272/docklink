package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DockDeckId
import com.example.data.DockDeckLayoutStyle
import com.example.ui.icons.filled.AspectRatio
import com.example.ui.icons.filled.Fullscreen
import com.example.ui.icons.filled.GridView
import com.example.ui.icons.filled.Remove
import com.example.ui.icons.filled.Tune
import com.example.ui.icons.filled.ViewCarousel

/**
 * Compact "+ Add" strip shown while editing Touch Grid when one or more decks have been removed.
 * Layout switching stays in Settings and Done lives directly in the collapsed top header.
 */
@Composable
fun DockGridEditRestoreStrip(
    hiddenDecks: List<DockDeckId>,
    onRestoreDeck: (DockDeckId) -> Unit,
    modifier: Modifier = Modifier
) {
    if (hiddenDecks.isEmpty()) return
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .testTag("dock_deck_edit_toolbar"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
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
    }
}

/**
 * Wraps any Dock deck (Classic Banner or Touch Grid tile) in iOS / One UI Quick Panel edit chrome
 * when [isEditing] is active: gentle wiggle, top-left minus Remove button, Move arrows,
 * Expand/Compact toggle, and Configure button.
 */
@Composable
fun EditableDockDeckWrapper(
    deckId: DockDeckId,
    isEditing: Boolean,
    jiggleSeed: Int,
    canMoveEarlier: Boolean,
    canMoveLater: Boolean,
    supportsResize: Boolean,
    isExpandedTile: Boolean,
    onRemove: () -> Unit,
    onMoveEarlier: () -> Unit,
    onMoveLater: () -> Unit,
    onToggleExpand: () -> Unit,
    onConfigure: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val wiggleAngle = if (isEditing) {
        val infiniteTransition = rememberInfiniteTransition(label = "deck_wiggle_${deckId.id}")
        val dir = if (jiggleSeed % 2 == 0) 1f else -1f
        val angle by infiniteTransition.animateFloat(
            initialValue = -0.45f * dir,
            targetValue = 0.45f * dir,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 155 + (jiggleSeed % 3) * 18),
                repeatMode = RepeatMode.Reverse
            ),
            label = "deck_wiggle_angle_${deckId.id}"
        )
        angle
    } else {
        0f
    }

    val useCompactChrome = supportsResize && !isExpandedTile

    Column(
        modifier = modifier.graphicsLayer {
            rotationZ = wiggleAngle
        },
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        AnimatedVisibility(
            visible = isEditing,
            enter = DockMotion.rowEnter,
            exit = DockMotion.rowExit
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dock_edit_controls_${deckId.id}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Top-left iOS / One UI minus Remove button (48.dp touch target)
                    IconButton(
                        onClick = onRemove,
                        modifier = Modifier.testTag("dock_edit_remove_${deckId.id}")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .background(MaterialTheme.colorScheme.errorContainer, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Remove,
                                contentDescription = "Remove ${deckId.label}",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    if (useCompactChrome) {
                        // Half-width tile: keep top bar spacious with just Remove + Expand
                        IconButton(
                            onClick = onToggleExpand,
                            modifier = Modifier.testTag("dock_edit_expand_${deckId.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Fullscreen,
                                contentDescription = "Expand ${deckId.label} to full width",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    } else {
                        // Full-width deck: Reorder + Expand/Shrink + Configure in one row
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(0.dp)
                        ) {
                            IconButton(
                                onClick = onMoveEarlier,
                                enabled = canMoveEarlier,
                                modifier = Modifier.testTag("dock_edit_move_up_${deckId.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.KeyboardArrowUp,
                                    contentDescription = "Move ${deckId.label} earlier",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = onMoveLater,
                                enabled = canMoveLater,
                                modifier = Modifier.testTag("dock_edit_move_down_${deckId.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.KeyboardArrowDown,
                                    contentDescription = "Move ${deckId.label} later",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = onToggleExpand,
                                modifier = Modifier.testTag("dock_edit_expand_${deckId.id}")
                            ) {
                                Icon(
                                    imageVector = if (supportsResize && isExpandedTile) {
                                        Icons.Filled.AspectRatio
                                    } else {
                                        Icons.Filled.Fullscreen
                                    },
                                    contentDescription = when {
                                        !supportsResize -> "Expand ${deckId.label} options"
                                        isExpandedTile -> "Shrink ${deckId.label} to compact tile"
                                        else -> "Expand ${deckId.label} to full width"
                                    },
                                    tint = if (supportsResize && isExpandedTile) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            if (supportsResize) {
                                IconButton(
                                    onClick = onConfigure,
                                    modifier = Modifier.testTag("dock_edit_configure_${deckId.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Tune,
                                        contentDescription = "Configure ${deckId.label}",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        content()

        // Half-width compact tile bottom bar for Reorder + Configure
        AnimatedVisibility(
            visible = isEditing && useCompactChrome,
            enter = DockMotion.rowEnter,
            exit = DockMotion.rowExit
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
                        modifier = Modifier.testTag("dock_edit_move_up_${deckId.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowUp,
                            contentDescription = "Move ${deckId.label} earlier",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onMoveLater,
                        enabled = canMoveLater,
                        modifier = Modifier.testTag("dock_edit_move_down_${deckId.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = "Move ${deckId.label} later",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onConfigure,
                        modifier = Modifier.testTag("dock_edit_configure_${deckId.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = "Configure ${deckId.label}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
