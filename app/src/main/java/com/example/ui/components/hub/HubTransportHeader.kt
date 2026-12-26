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
import androidx.compose.material3.HorizontalDivider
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
import com.example.ui.icons.automirrored.filled.OpenInNew
import com.example.ui.icons.filled.Apps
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
import com.example.ui.theme.MonoTextStyle

enum class HubViewMode {
    DECKS,
    TABS
}

enum class HubDomainFilter(val labelRes: Int, val shortCode: String) {
    ALL(R.string.hub_domain_all, "ALL"),
    SERVICES(R.string.hub_domain_services, "SVC"),
    REMOTE_DESKTOP(R.string.hub_domain_remote_desktop, "RD"),
    NETWORKING(R.string.hub_domain_networking, "NET"),
    FILES(R.string.hub_domain_files, "FILE"),
    TOYS(R.string.hub_domain_toys, "TOY"),
    ADMINISTRATION(R.string.hub_domain_admin, "ADM");

    fun iconVector(): ImageVector = when (this) {
        ALL -> Icons.Filled.Hub
        SERVICES -> Icons.Filled.Dns
        REMOTE_DESKTOP -> Icons.Filled.Monitor
        NETWORKING -> Icons.Filled.Lan
        FILES -> Icons.Filled.FolderOpen
        TOYS -> Icons.Filled.SportsEsports
        ADMINISTRATION -> Icons.Filled.Terminal
    }

    @Composable
    fun accentColor(): Color = when (this) {
        ALL -> MaterialTheme.colorScheme.primary
        SERVICES -> MaterialTheme.colorScheme.primary
        REMOTE_DESKTOP -> MaterialTheme.colorScheme.tertiary
        NETWORKING -> MaterialTheme.colorScheme.secondary
        FILES -> MaterialTheme.colorScheme.primary
        TOYS -> MaterialTheme.colorScheme.tertiary
        ADMINISTRATION -> MaterialTheme.colorScheme.secondary
    }

    companion object {
        val tabEntries: List<HubDomainFilter> = listOf(
            SERVICES,
            REMOTE_DESKTOP,
            NETWORKING,
            FILES,
            TOYS,
            ADMINISTRATION
        )
    }
}

/**
 * Pinned top bar matching ControlScreen, LinkTransportHeaderCard, and StreamTransportHeader:
 * Expandable status/layout drawer (Decks vs Tabs + Quick Actions) + Browser icon + mode/tab cycle tile.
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

    val modeChipColors = FilterChipDefaults.filterChipColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
        selectedLeadingIconColor = MaterialTheme.colorScheme.primary
    )

    val neutralActionColors = FilterChipDefaults.filterChipColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
        selectedLeadingIconColor = MaterialTheme.colorScheme.primary
    )

    val liveActionColors = FilterChipDefaults.filterChipColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
        selectedLeadingIconColor = MaterialTheme.colorScheme.secondary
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

            // Compact 48dp Refresh Pill matching CompactTerminalIconPill in Control/Link/Stream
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
                trailingIcon = Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = stringResource(R.string.action_open_builtin_browser),
                onClick = onOpenBuiltInBrowser,
                testTag = "hub_header_builtin_browser_button"
            )
        }

        // Expandable Dropdown Drawer: Decks / Tabs selector + Quick Actions
        AnimatedVisibility(
            visible = drawerExpanded,
            enter = DockMotion.panelEnter,
            exit = DockMotion.panelExit
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Row 1: Hub Layout Mode Selection (Decks vs Tabs)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = viewMode == HubViewMode.DECKS,
                            onClick = {
                                onSelectViewMode(HubViewMode.DECKS)
                                onDrawerExpandedChange(false)
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Dashboard,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = stringResource(R.string.hub_mode_decks),
                                    style = MonoTextStyle,
                                    fontWeight = if (viewMode == HubViewMode.DECKS) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            colors = modeChipColors,
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = viewMode == HubViewMode.DECKS,
                                borderColor = MaterialTheme.colorScheme.outlineVariant,
                                selectedBorderColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("hub_mode_decks_chip")
                        )

                        FilterChip(
                            selected = viewMode == HubViewMode.TABS,
                            onClick = {
                                onSelectViewMode(HubViewMode.TABS)
                                onDrawerExpandedChange(false)
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Apps,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = stringResource(R.string.hub_mode_tabs),
                                    style = MonoTextStyle,
                                    fontWeight = if (viewMode == HubViewMode.TABS) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            colors = modeChipColors,
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = viewMode == HubViewMode.TABS,
                                borderColor = MaterialTheme.colorScheme.outlineVariant,
                                selectedBorderColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("hub_mode_tabs_chip")
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                    // Row 2: Quick Action Chips (Refresh, Engines Toggle, Web Hub, App Settings, Restore Hidden Modes)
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
                                    text = stringResource(R.string.action_refresh),
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            colors = neutralActionColors,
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
                                    text = stringResource(
                                        if (readyCount > 0) R.string.hub_header_disable_engines
                                        else R.string.hub_header_enable_engines
                                    ),
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            colors = neutralActionColors,
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = readyCount > 0,
                                borderColor = MaterialTheme.colorScheme.outlineVariant,
                                selectedBorderColor = MaterialTheme.colorScheme.primary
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
                                    text = if (isWebHubRunning) "Web Hub :$activePort" else stringResource(R.string.hub_header_start_web_hub),
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            colors = liveActionColors,
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isWebHubRunning,
                                borderColor = MaterialTheme.colorScheme.outlineVariant,
                                selectedBorderColor = MaterialTheme.colorScheme.secondary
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
                                    text = stringResource(R.string.hub_header_app_settings),
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            colors = neutralActionColors,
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
                                colors = neutralActionColors,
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
}
