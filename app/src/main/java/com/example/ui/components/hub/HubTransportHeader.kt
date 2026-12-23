package com.example.ui.components.hub

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.DockMotion
import com.example.ui.components.StandardTransportCycleTile
import com.example.ui.icons.filled.Dns
import com.example.ui.icons.filled.ExpandLess
import com.example.ui.icons.filled.ExpandMore
import com.example.ui.icons.filled.FolderOpen
import com.example.ui.icons.filled.Hub
import com.example.ui.icons.filled.Lan
import com.example.ui.icons.filled.Language
import com.example.ui.icons.filled.Monitor
import com.example.ui.icons.filled.PowerSettingsNew
import com.example.ui.icons.filled.QrCode2
import com.example.ui.icons.filled.RestartAlt
import com.example.ui.icons.filled.Terminal
import com.example.ui.theme.MonoTextStyle

enum class HubDomainFilter(val label: String, val shortCode: String) {
    ALL("All", "ALL"),
    REMOTE_DESKTOP("Remote Desktop", "RD"),
    NETWORKING("Networking", "NET"),
    SHARING("Web Hub & Share", "WEB"),
    FILES("Files & Transfer", "FILE"),
    SERVICES("Services", "SVC"),
    ADMINISTRATION("Admin & Routines", "ADM");

    fun iconVector(): ImageVector = when (this) {
        ALL -> Icons.Filled.Hub
        REMOTE_DESKTOP -> Icons.Filled.Monitor
        NETWORKING -> Icons.Filled.Lan
        SHARING -> Icons.Filled.QrCode2
        FILES -> Icons.Filled.FolderOpen
        SERVICES -> Icons.Filled.Dns
        ADMINISTRATION -> Icons.Filled.Terminal
    }
}

/**
 * Pinned top bar matching ControlScreen, LinkTransportHeaderCard, and StreamTransportHeader:
 * Expandable status/domain pill + compact Browser icon pill + ALL/NET/RD/FILE/SVC/ADM/SHR cycle tile.
 */
@Composable
fun HubTransportHeader(
    activeFilter: HubDomainFilter,
    drawerExpanded: Boolean,
    onDrawerExpandedChange: (Boolean) -> Unit,
    readyCount: Int,
    totalCount: Int,
    isWebHubRunning: Boolean,
    activePort: Int,
    hiddenStreamModesCount: Int,
    onSelectFilter: (HubDomainFilter) -> Unit,
    onCycleFilter: () -> Unit,
    onOpenBuiltInBrowser: () -> Unit,
    onRefreshHub: () -> Unit,
    onToggleAllEngines: () -> Unit,
    onToggleWebHub: () -> Unit,
    onRestoreHiddenStreamModes: () -> Unit,
    onOpenSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isLive = isWebHubRunning || readyCount > 0
    val dotColor = when {
        isWebHubRunning -> MaterialTheme.colorScheme.secondary
        readyCount > 0 -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outline
    }

    val headerTitle = if (activeFilter == HubDomainFilter.ALL) {
        "Hub · All Domains"
    } else {
        "Hub · ${activeFilter.label}"
    }
    val headerSubtitle = buildString {
        append("$readyCount/$totalCount engines ON")
        if (isWebHubRunning) {
            append(" · Web Hub :$activePort")
        } else {
            append(" · Tap to switch domains")
        }
    }

    val neutralChipColors = FilterChipDefaults.filterChipColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        selectedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        selectedLabelColor = MaterialTheme.colorScheme.onSurface,
        selectedLeadingIconColor = MaterialTheme.colorScheme.onSurface
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Transparent)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = { onDrawerExpandedChange(!drawerExpanded) },
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("hub_connection_drawer_toggle")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = headerTitle,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = headerSubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = if (drawerExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (drawerExpanded) "Collapse hub domains" else "Switch hub domains or quick actions",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Compact 48dp Browser Pill matching CompactTerminalIconPill in Control/Link/Stream
            Surface(
                onClick = onOpenBuiltInBrowser,
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .widthIn(min = 48.dp)
                    .heightIn(min = 48.dp)
                    .testTag("hub_header_builtin_browser_button")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Language,
                        contentDescription = stringResource(R.string.action_open_builtin_browser),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Standard fixed-size 122x48dp domain cycle tile (matches Link / Control / Stream)
            StandardTransportCycleTile(
                label = activeFilter.shortCode,
                icon = activeFilter.iconVector(),
                contentDescription = "Cycle Hub domain: All, Remote Desktop, Networking, Web Hub & Share, Files & Transfer, Services, Admin & Routines",
                onClick = onCycleFilter,
                testTag = "hub_domain_cycle_btn"
            )
        }

        // Expandable Domain Switcher & Quick Action Chip Drawer (matches Link / Control / Stream)
        AnimatedVisibility(
            visible = drawerExpanded,
            enter = DockMotion.panelEnter,
            exit = DockMotion.panelExit
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Row 1: Domain Filter Chips (All, Networking, Remote Desktop, Files, Services, Administration, Sharing)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HubDomainFilter.entries.forEach { filter ->
                        val isSelected = activeFilter == filter
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                onSelectFilter(filter)
                                onDrawerExpandedChange(false)
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = filter.iconVector(),
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = "${filter.label} (${filter.shortCode})",
                                    style = MonoTextStyle,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            colors = neutralChipColors,
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isSelected,
                                borderColor = MaterialTheme.colorScheme.outlineVariant,
                                selectedBorderColor = MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier.testTag("hub_filter_${filter.name.lowercase()}")
                        )
                    }
                }

                // Row 2: Quick Action Chips (Refresh, Engines Toggle, Web Hub, Restore Hidden Modes)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = false,
                        onClick = onRefreshHub,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = {
                            Text(
                                text = "Refresh",
                                style = MonoTextStyle,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        colors = neutralChipColors,
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = false,
                            borderColor = MaterialTheme.colorScheme.outlineVariant,
                            selectedBorderColor = MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier.testTag("refresh_hub_all_button")
                    )

                    FilterChip(
                        selected = readyCount > 0,
                        onClick = onToggleAllEngines,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Hub,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = {
                            Text(
                                text = if (readyCount > 0) "Disable Engines" else "Enable Engines",
                                style = MonoTextStyle,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        colors = neutralChipColors,
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = readyCount > 0,
                            borderColor = MaterialTheme.colorScheme.outlineVariant,
                            selectedBorderColor = MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier.testTag("hub_addons_toggle_all_btn")
                    )

                    FilterChip(
                        selected = isWebHubRunning,
                        onClick = onToggleWebHub,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.PowerSettingsNew,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = {
                            Text(
                                text = if (isWebHubRunning) "Web Hub :$activePort" else "Start Web Hub",
                                style = MonoTextStyle,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        colors = neutralChipColors,
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isWebHubRunning,
                            borderColor = MaterialTheme.colorScheme.outlineVariant,
                            selectedBorderColor = MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier.testTag("hub_header_webhub_chip")
                    )

                    FilterChip(
                        selected = false,
                        onClick = {
                            onDrawerExpandedChange(false)
                            onOpenSettings()
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Settings,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = {
                            Text(
                                text = "App Settings",
                                style = MonoTextStyle,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        colors = neutralChipColors,
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = false,
                            borderColor = MaterialTheme.colorScheme.outlineVariant,
                            selectedBorderColor = MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier.testTag("hub_header_open_settings_chip")
                    )

                    if (hiddenStreamModesCount > 0) {
                        FilterChip(
                            selected = false,
                            onClick = onRestoreHiddenStreamModes,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.RestartAlt,
                                    contentDescription = stringResource(R.string.cd_restore_hidden_modes),
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = stringResource(R.string.restore_hidden_modes_chip, hiddenStreamModesCount),
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            colors = neutralChipColors,
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = false,
                                borderColor = MaterialTheme.colorScheme.outlineVariant,
                                selectedBorderColor = MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier.testTag("hub_restore_hidden_modes_chip")
                        )
                    }
                }
            }
        }
    }
}
