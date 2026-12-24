package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.model.AdbConnectionState
import com.example.core.terminal.DockTerminalContext
import com.example.data.ControlDeckTransportScope
import com.example.ui.icons.filled.Cast
import com.example.ui.icons.filled.Keyboard
import com.example.ui.icons.filled.Link
import com.example.ui.icons.filled.Mouse
import com.example.ui.icons.filled.PlayCircle
import com.example.ui.icons.filled.SportsEsports
import com.example.ui.icons.filled.Terminal
import com.example.ui.icons.filled.TouchApp
import com.example.ui.icons.filled.Usb
import com.example.ui.theme.MonoTextStyle

private data class ExpandedControlTile(
    val id: String,
    val titleRes: Int,
    val subtitleRes: Int,
    val badge: String,
    val icon: ImageVector
)

private val CONTROL_DECK_TILES = listOf(
    ExpandedControlTile("mouse", R.string.control_tile_mouse_title, R.string.control_tile_mouse_desc, "BT / ADB / RS", Icons.Filled.Mouse),
    ExpandedControlTile("gamepad", R.string.control_tile_gamepad_title, R.string.control_tile_gamepad_desc, "BT / RS / DSU", Icons.Filled.SportsEsports),
    ExpandedControlTile("keyboard", R.string.control_tile_keyboard_title, R.string.control_tile_keyboard_desc, "BT / ADB / RS", Icons.Filled.Keyboard),
    ExpandedControlTile("media", R.string.control_tile_media_title, R.string.control_tile_media_desc, "HID / ADB / RS", Icons.Filled.PlayCircle),
    ExpandedControlTile("passthrough", R.string.control_tile_passthrough_title, R.string.control_tile_passthrough_desc, "SH / UHID", Icons.Filled.Usb)
)

@Composable
internal fun ExpandedControlDeckView(
    activeControlInputMode: String,
    adbState: AdbConnectionState,
    connectedEndpoint: String?,
    controlDeckTransportScope: ControlDeckTransportScope,
    onSelectControlDeckTransportScope: (ControlDeckTransportScope) -> Unit,
    onSelectControlMode: (String) -> Unit,
    onOpenControlMode: (String) -> Unit,
    onMoveEarlier: (() -> Unit)? = null,
    onMoveLater: (() -> Unit)? = null,
    onHideDeck: (() -> Unit)? = null,
    onClose: () -> Unit
) {
    val visibleTiles = remember(controlDeckTransportScope) {
        when (controlDeckTransportScope) {
            ControlDeckTransportScope.ALL -> CONTROL_DECK_TILES
            ControlDeckTransportScope.ADB_CONTROL -> CONTROL_DECK_TILES.filter { it.id != "gamepad" }
            ControlDeckTransportScope.BT_CONTROL -> CONTROL_DECK_TILES.filter { it.id != "passthrough" }
            ControlDeckTransportScope.MOONLIGHT_CONTROL -> CONTROL_DECK_TILES.filter { it.id != "passthrough" }
        }
    }

    val normalizedActive = remember(activeControlInputMode, visibleTiles) {
        val base = when (activeControlInputMode) {
            "trackpad", "air_mouse" -> "mouse"
            else -> activeControlInputMode
        }
        if (visibleTiles.any { it.id == base }) base else visibleTiles.firstOrNull()?.id.orEmpty()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ExpandedDeckHeader(
            eyebrow = stringResource(R.string.deck_control_eyebrow),
            title = stringResource(R.string.expanded_deck_choose_input),
            accent = MaterialTheme.colorScheme.secondary,
            trailing = {
                TelemetryPill(
                    label = controlDeckTransportScope.shortBadge,
                    dotColor = MaterialTheme.colorScheme.secondary
                )
            },
            onClose = onClose
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ControlDeckTransportScope.entries.forEach { scope ->
                        FilterChip(
                            selected = controlDeckTransportScope == scope,
                            onClick = { onSelectControlDeckTransportScope(scope) },
                            label = { Text(scope.label, maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("expanded_control_scope_${scope.id}")
                        )
                    }
                    if (onHideDeck != null) {
                        AssistChip(
                            onClick = onHideDeck,
                            leadingIcon = {
                                Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text(stringResource(R.string.expanded_deck_remove), maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("expanded_control_hide_deck_btn")
                        )
                    }
                }
            }
            if ((controlDeckTransportScope == ControlDeckTransportScope.ALL || controlDeckTransportScope == ControlDeckTransportScope.ADB_CONTROL) &&
                !connectedEndpoint.isNullOrBlank()
            ) {
                item {
                    Text(
                        text = "Active Wireless ADB target: $connectedEndpoint",
                        style = MonoTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            visibleTiles.forEach { tile ->
                item(key = tile.id) {
                    val selected = tile.id == normalizedActive
                    Surface(
                        onClick = {
                            onSelectControlMode(tile.id)
                            onOpenControlMode(tile.id)
                        },
                        shape = MaterialTheme.shapes.large,
                        color = if (selected) {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 84.dp)
                            .testTag("expanded_control_tile_${tile.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = tile.icon,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = stringResource(tile.titleRes),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = tile.badge,
                                        style = MonoTextStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                                Text(
                                    text = stringResource(tile.subtitleRes),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.Filled.TouchApp,
                                contentDescription = stringResource(tile.titleRes),
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class ExpandedTerminalContextOption(
    val context: DockTerminalContext,
    val title: String,
    val subtitle: String,
    val badge: String,
    val icon: ImageVector
)

@Composable
internal fun ExpandedTerminalDeckView(
    adbState: AdbConnectionState,
    connectedEndpoint: String?,
    activeTerminalContext: DockTerminalContext,
    onSelectTerminalContext: (DockTerminalContext) -> Unit,
    onLaunchContextTerminal: (DockTerminalContext) -> Unit,
    onMoveEarlier: (() -> Unit)? = null,
    onMoveLater: (() -> Unit)? = null,
    onHideDeck: (() -> Unit)? = null,
    onClose: () -> Unit
) {
    val isAdbLive = adbState == AdbConnectionState.CONNECTED
    var scopeContextFilter by rememberSaveable { mutableStateOf("all") }

    val dockTitle = stringResource(R.string.terminal_opt_dock_title)
    val dockDesc = if (isAdbLive && !connectedEndpoint.isNullOrBlank()) {
        stringResource(R.string.terminal_opt_dock_desc_live, connectedEndpoint)
    } else {
        stringResource(R.string.terminal_opt_dock_desc)
    }
    val linkTitle = stringResource(R.string.terminal_opt_link_title)
    val linkDesc = stringResource(R.string.terminal_opt_link_desc)
    val controlTitle = stringResource(R.string.terminal_opt_control_title)
    val controlDesc = stringResource(R.string.terminal_opt_control_desc)
    val streamTitle = stringResource(R.string.terminal_opt_stream_title)
    val streamDesc = stringResource(R.string.terminal_opt_stream_desc)
    val adbLiveBadge = stringResource(R.string.deck_badge_adb_live)

    val allOptions = remember(isAdbLive, dockDesc, dockTitle, linkTitle, linkDesc, controlTitle, controlDesc, streamTitle, streamDesc, adbLiveBadge) {
        listOf(
            ExpandedTerminalContextOption(
                context = DockTerminalContext.DOCK,
                title = dockTitle,
                subtitle = dockDesc,
                badge = if (isAdbLive) adbLiveBadge else "DOCK",
                icon = Icons.Filled.Terminal
            ),
            ExpandedTerminalContextOption(
                context = DockTerminalContext.LINK,
                title = linkTitle,
                subtitle = linkDesc,
                badge = "LINK",
                icon = Icons.Filled.Link
            ),
            ExpandedTerminalContextOption(
                context = DockTerminalContext.CONTROL,
                title = controlTitle,
                subtitle = controlDesc,
                badge = "CONTROL",
                icon = Icons.Filled.SportsEsports
            ),
            ExpandedTerminalContextOption(
                context = DockTerminalContext.STREAM,
                title = streamTitle,
                subtitle = streamDesc,
                badge = "STREAM",
                icon = Icons.Filled.Cast
            )
        )
    }

    val visibleOptions = remember(allOptions, scopeContextFilter) {
        if (scopeContextFilter == "all") {
            allOptions
        } else {
            allOptions.filter { it.context.id == scopeContextFilter }.ifEmpty { allOptions }
        }
    }

    val activeOption = remember(visibleOptions, allOptions, activeTerminalContext) {
        visibleOptions.firstOrNull { it.context == activeTerminalContext }
            ?: allOptions.firstOrNull { it.context == activeTerminalContext }
            ?: visibleOptions.first()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ExpandedDeckHeader(
            eyebrow = stringResource(R.string.deck_terminal_eyebrow),
            title = activeOption.title,
            accent = MaterialTheme.colorScheme.tertiary,
            trailing = {
                TelemetryPill(
                    label = activeOption.badge,
                    dotColor = if (isAdbLive && activeOption.context == DockTerminalContext.DOCK) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.tertiary
                    }
                )
            },
            onClose = onClose
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = scopeContextFilter == "all",
                        onClick = { scopeContextFilter = "all" },
                        label = { Text(stringResource(R.string.expanded_deck_all_modes), maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("expanded_terminal_scope_all")
                    )
                    allOptions.forEach { opt ->
                        FilterChip(
                            selected = scopeContextFilter == opt.context.id,
                            onClick = {
                                scopeContextFilter = opt.context.id
                                onSelectTerminalContext(opt.context)
                            },
                            label = { Text(opt.title, maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("expanded_terminal_scope_${opt.context.id}")
                        )
                    }
                    if (onHideDeck != null) {
                        AssistChip(
                            onClick = onHideDeck,
                            leadingIcon = {
                                Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text(stringResource(R.string.expanded_deck_remove), maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("expanded_terminal_hide_deck_btn")
                        )
                    }
                }
            }

            item {
                Text(
                    text = stringResource(R.string.expanded_deck_choose_terminal),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }

            visibleOptions.forEach { option ->
                item(key = option.context.id) {
                    val selected = option.context == activeOption.context
                    Surface(
                        onClick = {
                            if (selected) {
                                onLaunchContextTerminal(option.context)
                            } else {
                                onSelectTerminalContext(option.context)
                            }
                        },
                        shape = MaterialTheme.shapes.large,
                        color = if (selected) {
                            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 82.dp)
                            .testTag("expanded_terminal_context_${option.context.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f),
                                modifier = Modifier.size(46.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = option.icon,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = option.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Text(
                                        text = if (selected) stringResource(R.string.expanded_deck_tap_to_open) else option.badge,
                                        style = MonoTextStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                                        color = MaterialTheme.colorScheme.tertiary,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                                Text(
                                    text = option.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeOption.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = activeOption.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Button(
                    onClick = { onLaunchContextTerminal(activeOption.context) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.tertiary,
                        contentColor = MaterialTheme.colorScheme.onTertiary
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("expanded_terminal_open_btn")
                ) {
                    Icon(
                        imageVector = activeOption.icon,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.expanded_deck_open_terminal_named, activeOption.title), fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}
