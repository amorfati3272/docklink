package com.example.ui.components.hub

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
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
import com.example.ui.components.common.HeaderActionGrid
import com.example.ui.components.common.HeaderActionItem
import com.example.ui.components.common.HeaderActionTone
import com.example.ui.components.common.HeaderDrawerCard
import com.example.ui.components.common.HeaderDrawerDivider
import com.example.ui.components.common.HeaderDrawerSectionLabel
import com.example.ui.components.common.HeaderSegmentItem
import com.example.ui.components.common.HeaderSegmentedRow
import com.example.ui.icons.filled.Apps
import com.example.ui.icons.filled.Cast
import com.example.ui.icons.filled.Dashboard
import com.example.ui.icons.filled.Dns
import com.example.ui.icons.filled.ExpandLess
import com.example.ui.icons.filled.ExpandMore
import com.example.ui.icons.filled.FolderOpen
import com.example.ui.icons.filled.Hub
import com.example.ui.icons.filled.Lan
import com.example.ui.icons.filled.Language
import com.example.ui.icons.filled.Monitor
import com.example.ui.icons.filled.PowerSettingsNew
import com.example.ui.icons.filled.RestartAlt
import com.example.ui.icons.filled.SportsEsports
import com.example.ui.icons.filled.Terminal

enum class HubViewMode {
    DECKS,
    TABS
}

enum class HubDomainFilter(val labelRes: Int, val shortCode: String) {
    ALL(R.string.hub_domain_all, "ALL"),
    HOSTING_BRIDGES(R.string.hub_domain_hosting_bridges, "HOST"),
    REMOTE_DESKTOP(R.string.hub_domain_remote_protocols, "RD"),
    SERVICES(R.string.hub_domain_services, "SVC"),
    NETWORKING(R.string.hub_domain_networking, "NET"),
    FILES(R.string.hub_domain_files, "FILE"),
    ADMINISTRATION(R.string.hub_domain_admin, "ADM"),
    TOYS(R.string.hub_domain_toys, "TOY");

    fun iconVector(): ImageVector = when (this) {
        ALL -> Icons.Filled.Hub
        HOSTING_BRIDGES -> Icons.Filled.Cast
        REMOTE_DESKTOP -> Icons.Filled.Monitor
        SERVICES -> Icons.Filled.Dns
        NETWORKING -> Icons.Filled.Lan
        FILES -> Icons.Filled.FolderOpen
        ADMINISTRATION -> Icons.Filled.Terminal
        TOYS -> Icons.Filled.SportsEsports
    }

    @Composable
    fun accentColor(): Color = when (this) {
        ALL -> MaterialTheme.colorScheme.primary
        HOSTING_BRIDGES -> MaterialTheme.colorScheme.secondary
        REMOTE_DESKTOP -> MaterialTheme.colorScheme.tertiary
        SERVICES -> MaterialTheme.colorScheme.primary
        NETWORKING -> MaterialTheme.colorScheme.secondary
        FILES -> MaterialTheme.colorScheme.primary
        ADMINISTRATION -> MaterialTheme.colorScheme.secondary
        TOYS -> MaterialTheme.colorScheme.tertiary
    }

    companion object {
        val tabEntries: List<HubDomainFilter> = listOf(
            HOSTING_BRIDGES,
            REMOTE_DESKTOP,
            SERVICES,
            NETWORKING,
            FILES,
            ADMINISTRATION,
            TOYS
        )
    }
}

/**
 * Pinned top bar matching ControlScreen, LinkTransportHeaderCard, and StreamTransportHeader:
 * Expandable status/layout drawer (unified 3-zone layout) + Refresh pill + Browser tile.
 */
@Composable
fun HubTransportHeader(
    viewMode: HubViewMode,
    activeTab: HubDomainFilter,
    drawerExpanded: Boolean,
    onDrawerExpandedChange: (Boolean) -> Unit,
    readyCount: Int,
    totalCount: Int,
    isWebHubRunning: Boolean,
    activePort: Int,
    hiddenStreamModesCount: Int,
    onSelectViewMode: (HubViewMode) -> Unit,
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

    val activeTabLabel = stringResource(activeTab.labelRes)
    val headerTitle = if (viewMode == HubViewMode.DECKS) {
        stringResource(R.string.hub_header_decks)
    } else {
        stringResource(R.string.hub_header_domain, activeTabLabel)
    }
    val enginesText = stringResource(R.string.hub_header_engines_on, readyCount, totalCount)
    val decksViewLabel = stringResource(R.string.hub_header_decks_view)
    val tabsViewLabel = stringResource(R.string.hub_header_tabs_view)
    val headerSubtitle = buildString {
        append(enginesText)
        if (isWebHubRunning) {
            append(" · Web Hub :$activePort")
        } else {
            append(" · ")
            append(if (viewMode == HubViewMode.DECKS) decksViewLabel else tabsViewLabel)
        }
    }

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
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isLive) dotColor.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant
                ),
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
                            color = if (isWebHubRunning) dotColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = if (drawerExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (drawerExpanded) "Collapse hub menu" else "Open hub view mode and actions",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Compact 48dp Refresh Pill
            Surface(
                onClick = onRefreshHub,
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .widthIn(min = 48.dp)
                    .heightIn(min = 48.dp)
                    .testTag("hub_header_refresh_button")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = stringResource(R.string.action_refresh),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Standard fixed-size 122x48dp Browser transport tile
            StandardTransportCycleTile(
                label = stringResource(R.string.hub_header_browser_short),
                icon = Icons.Filled.Language,
                trailingIcon = null,
                contentDescription = stringResource(R.string.action_open_builtin_browser),
                onClick = onOpenBuiltInBrowser,
                testTag = "hub_header_builtin_browser_button"
            )
        }

        // Unified 3-zone Expandable Drawer
        AnimatedVisibility(
            visible = drawerExpanded,
            enter = DockMotion.panelEnter,
            exit = DockMotion.panelExit
        ) {
            HeaderDrawerCard(maxHeight = 360.dp) {
                // Zone 1: View Mode Segmented Selector (Decks | Tabs)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    HeaderDrawerSectionLabel(text = stringResource(R.string.drawer_section_view_mode))
                    HeaderSegmentedRow(
                        items = listOf(
                            HeaderSegmentItem(
                                label = stringResource(R.string.hub_mode_decks),
                                icon = Icons.Filled.Dashboard,
                                selected = viewMode == HubViewMode.DECKS,
                                testTag = "hub_mode_decks_chip",
                                onClick = {
                                    onSelectViewMode(HubViewMode.DECKS)
                                    onDrawerExpandedChange(false)
                                }
                            ),
                            HeaderSegmentItem(
                                label = stringResource(R.string.hub_mode_tabs),
                                icon = Icons.Filled.Apps,
                                selected = viewMode == HubViewMode.TABS,
                                testTag = "hub_mode_tabs_chip",
                                onClick = {
                                    onSelectViewMode(HubViewMode.TABS)
                                    onDrawerExpandedChange(false)
                                }
                            )
                        )
                    )
                }

                HeaderDrawerDivider()

                // Zone 2: Live Status Controls (Engines & Web Hub side-by-side, zero clipping)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    HeaderDrawerSectionLabel(text = stringResource(R.string.drawer_section_live_controls))
                    HeaderActionGrid(
                        columns = 2,
                        items = listOf(
                            HeaderActionItem(
                                label = stringResource(R.string.hub_engines_status_short, readyCount, totalCount),
                                subtitle = stringResource(
                                    if (readyCount > 0) R.string.hub_header_disable_engines
                                    else R.string.hub_header_enable_engines
                                ),
                                icon = Icons.Filled.Hub,
                                selected = readyCount > 0,
                                tone = HeaderActionTone.PRIMARY,
                                statusDotColor = if (readyCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                testTag = "hub_addons_toggle_all_btn",
                                onClick = onToggleAllEngines
                            ),
                            HeaderActionItem(
                                label = if (isWebHubRunning) "Web Hub :$activePort" else "Web Hub",
                                subtitle = if (isWebHubRunning) {
                                    stringResource(R.string.action_stop)
                                } else {
                                    stringResource(R.string.hub_header_start_web_hub)
                                },
                                icon = Icons.Filled.PowerSettingsNew,
                                selected = isWebHubRunning,
                                tone = HeaderActionTone.SECONDARY,
                                statusDotColor = if (isWebHubRunning) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline,
                                testTag = "hub_header_webhub_chip",
                                onClick = onToggleWebHub
                            )
                        )
                    )
                }

                HeaderDrawerDivider()

                // Zone 3: Secondary Actions (duplicate Refresh removed; clean balanced row)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    HeaderDrawerSectionLabel(text = stringResource(R.string.drawer_section_actions))
                    val actions = buildList {
                        add(
                            HeaderActionItem(
                                label = stringResource(R.string.hub_header_app_settings),
                                icon = Icons.Filled.Settings,
                                testTag = "hub_header_open_settings_chip",
                                onClick = {
                                    onDrawerExpandedChange(false)
                                    onOpenSettings()
                                }
                            )
                        )
                        if (hiddenStreamModesCount > 0) {
                            add(
                                HeaderActionItem(
                                    label = stringResource(R.string.restore_hidden_modes_chip, hiddenStreamModesCount),
                                    icon = Icons.Filled.RestartAlt,
                                    testTag = "hub_restore_hidden_modes_chip",
                                    onClick = onRestoreHiddenStreamModes
                                )
                            )
                        }
                    }
                    HeaderActionGrid(
                        columns = if (actions.size > 1) 2 else 1,
                        items = actions
                    )
                }
            }
        }
    }
}
