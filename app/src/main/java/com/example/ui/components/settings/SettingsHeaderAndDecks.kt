package com.example.ui.components.settings

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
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
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.DockMotion
import com.example.ui.components.SectionHeader
import com.example.ui.components.StandardTransportCycleTile
import com.example.ui.components.common.HeaderActionGrid
import com.example.ui.components.common.HeaderActionItem
import com.example.ui.components.common.HeaderDrawerCard
import com.example.ui.components.common.HeaderDrawerDivider
import com.example.ui.components.common.HeaderDrawerSectionLabel
import com.example.ui.components.common.HeaderSegmentItem
import com.example.ui.components.common.HeaderSegmentedRow
import com.example.ui.icons.filled.Apps
import com.example.ui.icons.filled.BatterySaver
import com.example.ui.icons.filled.Dashboard
import com.example.ui.icons.filled.DisplaySettings
import com.example.ui.icons.filled.ExpandLess
import com.example.ui.icons.filled.ExpandMore
import com.example.ui.icons.filled.GridView
import com.example.ui.icons.filled.Palette
import com.example.ui.icons.filled.Save
import com.example.ui.icons.filled.Security
import com.example.ui.icons.filled.Tune

enum class SettingsViewMode {
    DECKS,
    TABS
}

enum class SettingsTab(
    val id: String,
    @StringRes val labelRes: Int
) {
    APPEARANCE("appearance", R.string.settings_section_appearance),
    DECKS("decks", R.string.settings_section_decks),
    DEFAULTS("defaults", R.string.settings_section_defaults),
    POWER("power", R.string.settings_section_power),
    PRIVACY("privacy", R.string.settings_section_privacy),
    SYSTEM("system", R.string.settings_section_system);

    fun iconVector(): ImageVector = when (this) {
        APPEARANCE -> Icons.Filled.Palette
        DECKS -> Icons.Filled.GridView
        DEFAULTS -> Icons.Filled.DisplaySettings
        POWER -> Icons.Filled.BatterySaver
        PRIVACY -> Icons.Filled.Security
        SYSTEM -> Icons.Filled.Tune
    }

    @Composable
    fun accentColor(): Color = when (this) {
        APPEARANCE -> MaterialTheme.colorScheme.primary
        DECKS -> MaterialTheme.colorScheme.tertiary
        DEFAULTS -> MaterialTheme.colorScheme.primary
        POWER -> MaterialTheme.colorScheme.secondary
        PRIVACY -> MaterialTheme.colorScheme.tertiary
        SYSTEM -> MaterialTheme.colorScheme.secondary
    }
}

/**
 * Hub-matched pinned top bar for Settings:
 * Back button + expandable status/view-mode drawer + 1-tap Decks/Tabs switch tile.
 */
@Composable
fun SettingsTransportHeader(
    viewMode: SettingsViewMode,
    activeTab: SettingsTab,
    drawerExpanded: Boolean,
    onDrawerExpandedChange: (Boolean) -> Unit,
    onSelectViewMode: (SettingsViewMode) -> Unit,
    onNavigateBack: () -> Unit,
    onOpenStartupGuide: () -> Unit,
    onExportBackup: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dotColor = if (viewMode == SettingsViewMode.DECKS) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.secondary
    }
    val activeTabLabel = stringResource(activeTab.labelRes)
    val headerTitle = if (viewMode == SettingsViewMode.DECKS) {
        stringResource(R.string.settings_header_decks)
    } else {
        stringResource(R.string.settings_header_tab, activeTabLabel)
    }
    val viewLabel = stringResource(
        if (viewMode == SettingsViewMode.DECKS) R.string.hub_header_decks_view
        else R.string.hub_header_tabs_view
    )
    val headerSubtitle = stringResource(R.string.settings_header_subtitle, SettingsTab.entries.size, viewLabel)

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
                onClick = onNavigateBack,
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("settings_back_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.settings_back_cd),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Surface(
                onClick = { onDrawerExpandedChange(!drawerExpanded) },
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (drawerExpanded) dotColor.copy(alpha = 0.5f)
                    else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("settings_view_mode_drawer_toggle")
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
                        contentDescription = stringResource(
                            if (drawerExpanded) R.string.settings_drawer_collapse_cd
                            else R.string.settings_drawer_expand_cd
                        ),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            StandardTransportCycleTile(
                label = stringResource(
                    if (viewMode == SettingsViewMode.DECKS) R.string.hub_mode_decks
                    else R.string.hub_mode_tabs
                ),
                icon = if (viewMode == SettingsViewMode.DECKS) Icons.Filled.Dashboard else Icons.Filled.Apps,
                contentDescription = stringResource(R.string.settings_toggle_view_mode_cd),
                onClick = {
                    val next = if (viewMode == SettingsViewMode.DECKS) SettingsViewMode.TABS
                    else SettingsViewMode.DECKS
                    onSelectViewMode(next)
                },
                testTag = "settings_view_mode_cycle_btn"
            )
        }

        AnimatedVisibility(
            visible = drawerExpanded,
            enter = DockMotion.panelEnter,
            exit = DockMotion.panelExit
        ) {
            HeaderDrawerCard(maxHeight = 320.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    HeaderDrawerSectionLabel(text = stringResource(R.string.drawer_section_view_mode))
                    HeaderSegmentedRow(
                        items = listOf(
                            HeaderSegmentItem(
                                label = stringResource(R.string.hub_mode_decks),
                                icon = Icons.Filled.Dashboard,
                                selected = viewMode == SettingsViewMode.DECKS,
                                testTag = "settings_mode_decks_chip",
                                onClick = {
                                    onSelectViewMode(SettingsViewMode.DECKS)
                                    onDrawerExpandedChange(false)
                                }
                            ),
                            HeaderSegmentItem(
                                label = stringResource(R.string.hub_mode_tabs),
                                icon = Icons.Filled.Apps,
                                selected = viewMode == SettingsViewMode.TABS,
                                testTag = "settings_mode_tabs_chip",
                                onClick = {
                                    onSelectViewMode(SettingsViewMode.TABS)
                                    onDrawerExpandedChange(false)
                                }
                            )
                        )
                    )
                }

                HeaderDrawerDivider()

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    HeaderDrawerSectionLabel(text = stringResource(R.string.drawer_section_quick_actions))
                    HeaderActionGrid(
                        columns = 2,
                        items = listOf(
                            HeaderActionItem(
                                label = stringResource(R.string.settings_action_startup_guide),
                                icon = Icons.Filled.Info,
                                testTag = "settings_drawer_guide_btn",
                                onClick = {
                                    onDrawerExpandedChange(false)
                                    onOpenStartupGuide()
                                }
                            ),
                            HeaderActionItem(
                                label = stringResource(R.string.settings_action_export_backup),
                                icon = Icons.Filled.Save,
                                testTag = "settings_drawer_export_btn",
                                onClick = {
                                    onDrawerExpandedChange(false)
                                    onExportBackup()
                                }
                            )
                        )
                    )
                }
            }
        }
    }
}

/**
 * Collapsible deck card matching HubCollapsibleSection visually.
 */
@Composable
fun SettingsCollapsibleSection(
    title: String,
    summary: String,
    icon: ImageVector,
    accentColor: Color,
    expanded: Boolean,
    alwaysExpanded: Boolean,
    onToggle: () -> Unit,
    testTag: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = DockMotion.sizeSpring)
    ) {
        if (alwaysExpanded) {
            SectionHeader(
                title = title,
                icon = icon
            )
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
        } else {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (expanded) accentColor.copy(alpha = 0.42f)
                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                ),
                tonalElevation = if (expanded) 1.dp else 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 78.dp)
                            .background(
                                if (expanded) accentColor.copy(alpha = 0.08f)
                                else Color.Transparent
                            )
                            .clickable(onClick = onToggle)
                            .testTag(testTag)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(accentColor.copy(alpha = if (expanded) 0.2f else 0.12f))
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = title.uppercase(),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.5.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = summary,
                                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                            tint = if (expanded) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    AnimatedVisibility(
                        visible = expanded,
                        enter = DockMotion.panelEnter,
                        exit = DockMotion.panelExit
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            HorizontalDivider(color = accentColor.copy(alpha = 0.18f))
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                content = content
                            )
                        }
                    }
                }
            }
        }
    }
}
