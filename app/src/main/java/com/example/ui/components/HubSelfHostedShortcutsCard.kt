package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.integrations.SelfHostedAltIpsConfig
import com.example.core.integrations.SelfHostedCategory
import com.example.core.integrations.SelfHostedPresets
import com.example.core.integrations.SelfHostedRoute
import com.example.ui.icons.filled.ExpandLess
import com.example.ui.icons.filled.ExpandMore
import com.example.ui.icons.filled.Lan
import com.example.ui.icons.filled.Language
import com.example.ui.icons.filled.VpnLock
import com.example.ui.theme.MonoTextStyle

/**
 * Hub card listing 22 open-source self-hosted shortcuts with their default ports
 * and shared LAN / Tailnet / WireGuard alt IP switcher.
 */
@Composable
fun HubSelfHostedShortcutsCard(
    altIps: SelfHostedAltIpsConfig,
    fallbackLanIp: String,
    fallbackTailnetIp: String,
    fallbackWireGuardIp: String,
    onUpdateAltIps: ((SelfHostedAltIpsConfig) -> SelfHostedAltIpsConfig) -> Unit,
    onOpenUrl: (url: String, title: String) -> Unit,
    onPinShortcut: (name: String, url: String) -> Unit,
    onAddShortcut: (() -> Unit)? = null,
    hiddenPresetIds: Set<String> = emptySet(),
    onNotify: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    var expanded by rememberSaveable { mutableStateOf(true) }
    var showAltIpEditor by rememberSaveable { mutableStateOf(false) }
    var selectedCategory by rememberSaveable { mutableStateOf(SelfHostedCategory.ALL.id) }
    val activeCategory = SelfHostedCategory.entries.firstOrNull { it.id == selectedCategory } ?: SelfHostedCategory.ALL

    val resolvedHost = altIps.resolveHost(fallbackLanIp, fallbackTailnetIp, fallbackWireGuardIp).ifBlank { "192.168.1.100" }
    val visibleCatalog = remember(hiddenPresetIds) {
        if (hiddenPresetIds.isEmpty()) SelfHostedPresets.CATALOG
        else SelfHostedPresets.CATALOG.filterNot { it.id in hiddenPresetIds }
    }
    val filteredPresets = remember(activeCategory, visibleCatalog) {
        if (activeCategory == SelfHostedCategory.ALL) visibleCatalog
        else visibleCatalog.filter { it.category == activeCategory }
    }

    MachinedCard(
        borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f),
        modifier = modifier.animateContentSize(animationSpec = DockMotion.sizeSpring)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable { expanded = !expanded }
                .testTag("hub_selfhosted_toggle_btn"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Filled.Language, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(22.dp))
                Column {
                    Text(stringResource(R.string.hub_selfhosted_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        stringResource(R.string.hub_selfhosted_subtitle, altIps.route.label, resolvedHost, visibleCatalog.size),
                        style = MonoTextStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (onAddShortcut != null) {
                    FilledTonalButton(
                        onClick = onAddShortcut,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("add_custom_shortcut_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.action_add_shortcut), maxLines = 1, softWrap = false)
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Collapse self-hosted shortcuts" else "Expand self-hosted shortcuts",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = DockMotion.panelEnter,
            exit = DockMotion.panelExit
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Spacer(Modifier.height(2.dp))

                // Route switcher chips: Auto / LAN / Tailnet / WireGuard + IPs toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SelfHostedRoute.entries.forEach { route ->
                            val ipLabel = when (route) {
                                SelfHostedRoute.AUTO -> stringResource(R.string.label_auto)
                                SelfHostedRoute.LAN -> "LAN"
                                SelfHostedRoute.TAILNET -> "Tailnet"
                                SelfHostedRoute.WIREGUARD -> "WireGuard"
                            }
                            FilterChip(
                                selected = altIps.route == route,
                                onClick = { onUpdateAltIps { it.copy(route = route) } },
                                leadingIcon = when (route) {
                                    SelfHostedRoute.LAN -> { { Icon(Icons.Filled.Lan, null, Modifier.size(14.dp)) } }
                                    SelfHostedRoute.TAILNET, SelfHostedRoute.WIREGUARD -> {
                                        { Icon(Icons.Filled.VpnLock, null, Modifier.size(14.dp)) }
                                    }
                                    SelfHostedRoute.AUTO -> null
                                },
                                label = { Text(ipLabel, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    TextButton(
                        onClick = { showAltIpEditor = !showAltIpEditor },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("hub_selfhosted_edit_ips_btn")
                    ) {
                        Icon(Icons.Filled.Settings, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("IPs")
                    }
                }

                AnimatedVisibility(visible = showAltIpEditor) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        OutlinedTextField(
                            value = altIps.lanIp,
                            onValueChange = { v -> onUpdateAltIps { it.copy(lanIp = v) } },
                            label = { Text("LAN IP (fallback: ${fallbackLanIp.ifBlank { "192.168.1.100" }})") },
                            singleLine = true,
                            textStyle = MonoTextStyle,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = altIps.tailnetIp,
                                onValueChange = { v -> onUpdateAltIps { it.copy(tailnetIp = v) } },
                                label = { Text("Tailnet IP") },
                                singleLine = true,
                                textStyle = MonoTextStyle,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = altIps.wireguardIp,
                                onValueChange = { v -> onUpdateAltIps { it.copy(wireguardIp = v) } },
                                label = { Text("WireGuard IP") },
                                singleLine = true,
                                textStyle = MonoTextStyle,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Category chips
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SelfHostedCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = activeCategory == cat,
                            onClick = { selectedCategory = cat.id },
                            label = { Text(cat.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            filteredPresets.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pair.forEach { preset ->
                        val url = preset.buildUrl(resolvedHost)
                        Surface(
                            onClick = { onOpenUrl(url, preset.name) },
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.weight(1f).heightIn(min = 56.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        preset.name,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        ":${preset.defaultPort} · ${preset.description}",
                                        style = MonoTextStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        onPinShortcut(preset.name, url)
                                        clipboard.setText(AnnotatedString(url))
                                        onNotify("Pinned ${preset.name} ($url)")
                                    }
                                ) {
                                    Icon(
                                        Icons.Filled.Add,
                                        contentDescription = "Pin ${preset.name}",
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                    if (pair.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
                }
            }
        }
    }
}
