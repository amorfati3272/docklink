package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.model.TargetAppEntry
import com.example.ui.theme.MonoTextStyle

@Composable
fun GameModeAppPickerCard(
    targetApps: List<TargetAppEntry>,
    isLoadingApps: Boolean,
    selectedPackage: String,
    pinnedPackages: Set<String> = emptySet(),
    isAdbConnected: Boolean,
    onRefreshApps: () -> Unit,
    onLaunchApp: (TargetAppEntry) -> Unit,
    onTogglePinApp: (TargetAppEntry) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedCategory by remember { mutableStateOf<TargetAppEntry.Category?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    val filtered = remember(targetApps, selectedCategory, searchQuery) {
        val q = searchQuery.trim().lowercase()
        targetApps.filter { entry ->
            val catOk = selectedCategory == null || entry.category == selectedCategory
            val queryOk = q.isEmpty() ||
                entry.label.lowercase().contains(q) ||
                entry.packageName.lowercase().contains(q)
            catOk && queryOk
        }
    }

    MachinedCard(
        modifier = modifier,
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
    ) {
        SectionHeader(
            title = "Game Mode Target App Picker",
            icon = Icons.Filled.SportsEsports,
            trailing = {
                IconButton(
                    onClick = onRefreshApps,
                    enabled = !isLoadingApps,
                    modifier = Modifier.testTag("game_mode_refresh_apps_button")
                ) {
                    if (isLoadingApps) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Refresh target apps",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Browse Launchers, Games & Emulators installed on your connected target and launch directly into Game Mode.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))

        // Category Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedCategory == null,
                onClick = { selectedCategory = null },
                label = { Text("All (${targetApps.size})") },
                modifier = Modifier.testTag("game_filter_all")
            )
            TargetAppEntry.Category.entries.forEach { cat ->
                val count = targetApps.count { it.category == cat }
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text("${cat.label} ($count)") },
                    modifier = Modifier.testTag("game_filter_${cat.name.lowercase()}")
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search games, emulators, or packages...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("game_mode_search_input")
        )

        Spacer(Modifier.height(10.dp))

        when {
            isLoadingApps -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("Querying installed apps over Wireless ADB...", style = MaterialTheme.typography.bodySmall)
                }
            }
            targetApps.isEmpty() -> {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isAdbConnected) "No apps loaded yet. Tap Load to scan target."
                            else "Connect Wireless ADB in the Dock tab to browse target apps.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        if (isAdbConnected) {
                            Spacer(Modifier.width(8.dp))
                            FilledTonalButton(
                                onClick = onRefreshApps,
                                modifier = Modifier.testTag("game_mode_load_apps_button")
                            ) {
                                Text("Load")
                            }
                        }
                    }
                }
            }
            filtered.isEmpty() -> {
                Text(
                    text = "No apps match \"$searchQuery\".",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            else -> {
                val visibleApps = filtered.take(16)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    visibleApps.forEach { entry ->
                        val isSelected = entry.packageName == selectedPackage
                        val catColor = when (entry.category) {
                            TargetAppEntry.Category.GAME -> MaterialTheme.colorScheme.secondary
                            TargetAppEntry.Category.LAUNCHER -> MaterialTheme.colorScheme.tertiary
                            TargetAppEntry.Category.OTHER -> MaterialTheme.colorScheme.primary
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = entry.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = entry.category.label.uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = catColor
                                        )
                                    }
                                    Text(
                                        text = entry.packageName,
                                        style = MonoTextStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.width(4.dp))
                                val isPinned = entry.packageName in pinnedPackages
                                IconButton(
                                    onClick = { onTogglePinApp(entry) },
                                    modifier = Modifier.testTag("pin_game_${entry.packageName}")
                                ) {
                                    Icon(
                                        imageVector = if (isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                        contentDescription = if (isPinned) stringResource(R.string.cd_unpin_app) else stringResource(R.string.cd_pin_app),
                                        tint = if (isPinned) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                FilledTonalButton(
                                    onClick = { onLaunchApp(entry) },
                                    modifier = Modifier.testTag("launch_game_${entry.packageName}")
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Launch")
                                }
                            }
                        }
                    }
                    if (filtered.size > visibleApps.size) {
                        Text(
                            text = "Showing ${visibleApps.size} of ${filtered.size} matching apps — refine search to filter.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
