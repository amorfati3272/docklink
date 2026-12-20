package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.integrations.HomeServerClient
import com.example.data.DockSettings
import com.example.ui.HomeServerUiState
import com.example.ui.components.MachinedCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.TelemetryPill
import com.example.ui.theme.MonoTextStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class HomeServerServiceDef(
    val key: String,
    val title: String,
    val subtitle: String,
    val scheme: String? = null,
    val port: Int? = null,
    val fixedUrl: String? = null,
    val isOptional: Boolean = false,
    val isOnline: Boolean = false
) {
    fun resolveUrl(host: String, qbitPort: Int?): String? {
        if (fixedUrl != null) return fixedUrl
        if (host.isBlank() || scheme == null || port == null) return null
        val effectivePort = if (key == "service:qbit" && qbitPort != null) qbitPort else port
        return "$scheme://$host:$effectivePort"
    }

    fun effectivePort(qbitPort: Int?): Int? =
        if (key == "service:qbit" && qbitPort != null) qbitPort else port
}

val HOME_SERVER_SERVICES: List<HomeServerServiceDef> = listOf(
    // Core PC Services
    HomeServerServiceDef("port:8096", "Jellyfin", "Media library", "http", 8096),
    HomeServerServiceDef("service:qbit", "qBittorrent", "Downloads", "http", 8080),
    HomeServerServiceDef("port:47990", "Vibepollo", "Streaming settings", "https", 47990),
    // Optional PC Services
    HomeServerServiceDef("port:3000", "Open WebUI", "Local AI", "http", 3000, isOptional = true),
    HomeServerServiceDef("port:9696", "Prowlarr", "Indexer search", "http", 9696, isOptional = true),
    HomeServerServiceDef("port:9117", "Jackett", "Indexer search", "http", 9117, isOptional = true),
    HomeServerServiceDef("port:6500", "RDT-Client", "Cloud downloads", "http", 6500, isOptional = true),
    HomeServerServiceDef("port:11434", "Ollama API", "Model backend", "http", 11434, isOptional = true),
    HomeServerServiceDef("port:5252", "Tailscale WebUI", "Device settings", "http", 5252, isOnline = true),
    // Online Services
    HomeServerServiceDef("url:torbox", "TorBox", "Cloud downloads", fixedUrl = "https://torbox.app/dashboard", isOnline = true),
    HomeServerServiceDef("url:ts_admin", "Tailscale Admin", "Network management", fixedUrl = "https://login.tailscale.com/admin/machines", isOnline = true),
    HomeServerServiceDef("url:stremio", "Stremio Web", "Web player", fixedUrl = "https://web.stremio.com/", isOnline = true)
)

@Composable
fun HomeServerFavoritesCard(
    favorites: Set<String>,
    host: String,
    homeSnapshot: HomeServerClient.HomeSnapshot?,
    onOpenUrl: (String, String) -> Unit,
    onToggleFavorite: (String) -> Unit
) {
    val pinned = remember(favorites) {
        HOME_SERVER_SERVICES.filter { it.key in favorites }
    }
    if (pinned.isEmpty()) return

    MachinedCard(borderColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)) {
        SectionHeader(
            title = "Pinned Favorites",
            icon = Icons.Filled.Star
        )
        Spacer(Modifier.height(10.dp))
        ServiceCardGrid(
            services = pinned,
            host = host,
            homeSnapshot = homeSnapshot,
            favorites = favorites,
            onOpenUrl = onOpenUrl,
            onToggleFavorite = onToggleFavorite
        )
    }
}

@Composable
fun HomeServerDashboardSection(
    settings: DockSettings,
    homeState: HomeServerUiState,
    resolvedHost: String,
    onConfigureHost: () -> Unit,
    onRefreshHome: () -> Unit,
    onOpenUrl: (String, String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onSetHideInactive: (Boolean) -> Unit,
    onSetPerformanceExpanded: (Boolean) -> Unit,
    onTogglePerformancePause: () -> Unit,
    onPingPeer: (HomeServerClient.PeerStatus) -> Unit,
    onRefreshNetwork: () -> Unit,
    onAddPortShortcut: (title: String, subtitle: String, url: String) -> Unit,
    onWakePc: () -> Unit = {}
) {
    val clipboard = LocalClipboardManager.current
    val timeFormatter = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }
    val snap = homeState.homeSnapshot
    val hasConfiguredUrl = settings.homeServerUrl.isNotBlank()

    var showPerf by rememberSaveable { mutableStateOf(false) }
    var showPeers by rememberSaveable { mutableStateOf(false) }
    var showNetwork by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(settings.homeServerUrl) {
        if (settings.homeServerUrl.isNotBlank() && homeState.homeSnapshot == null && !homeState.isRefreshingHome) {
            onRefreshHome()
        }
    }

    LaunchedEffect(showPerf, settings.homeServerUrl) {
        onSetPerformanceExpanded(showPerf && settings.homeServerUrl.isNotBlank())
    }

    DisposableEffect(Unit) {
        onDispose { onSetPerformanceExpanded(false) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Home Server Connection & Summary Card
        MachinedCard(
            borderColor = if (snap != null) MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Dns, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                    Column {
                        Text(
                            text = snap?.deviceName ?: "Tailscale Home Server",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                !hasConfiguredUrl -> "Connect to your Tailscale Home PC dashboard"
                                homeState.lastHomeUpdatedMs > 0L ->
                                    "${resolvedHost.ifBlank { settings.homeServerUrl }} · ${timeFormatter.format(Date(homeState.lastHomeUpdatedMs))}"
                                else -> settings.homeServerUrl
                            },
                            style = MonoTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (hasConfiguredUrl) {
                        IconButton(
                            onClick = onRefreshHome,
                            enabled = !homeState.isRefreshingHome,
                            modifier = Modifier.testTag("refresh_home_server_button")
                        ) {
                            if (homeState.isRefreshingHome) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Filled.Refresh, contentDescription = "Refresh Home Server", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    IconButton(
                        onClick = onConfigureHost,
                        modifier = Modifier.testTag("edit_home_server_button")
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = "Configure Home Server URL", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            if (!hasConfiguredUrl) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Paste your Tailscale Serve Web UI address (e.g. https://my-pc.tailnet.ts.net/index.html) or Tailscale IP (100.x.y.z) for 1-tap web access, live PC metrics, services, peer ping, and port inspector.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = onConfigureHost,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("setup_home_server_button")
                ) {
                    Icon(Icons.Filled.Dns, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Set Home Server Address", fontWeight = FontWeight.Bold)
                }
            } else {
                if (!homeState.homeError.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = homeState.homeError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SummaryStatTile("Tailscale", snap?.tailscaleState ?: "—", Modifier.weight(1f))
                    SummaryStatTile("Private IP", snap?.tailscaleIp?.ifBlank { resolvedHost } ?: resolvedHost.ifBlank { "—" }, Modifier.weight(1f))
                    SummaryStatTile("Uptime", HomeServerClient.formatUptime(snap?.uptimeSeconds), Modifier.weight(1f))
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = { onOpenUrl(settings.homeServerUrl, "Home Server") },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("open_home_server_browser_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open Web")
                    }
                    OutlinedButton(
                        onClick = { clipboard.setText(AnnotatedString(resolvedHost.ifBlank { settings.homeServerUrl })) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("copy_home_host_button")
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy host", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Host")
                    }
                    if (resolvedHost.isNotBlank()) {
                        OutlinedButton(
                            onClick = { clipboard.setText(AnnotatedString("$resolvedHost:3389")) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("copy_rdp_host_button")
                        ) {
                            Text("RDP")
                        }
                    }
                }
                if (settings.homePcMacAddress.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = onWakePc,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("wake_home_pc_button")
                    ) {
                        Icon(Icons.Filled.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Wake PC (${settings.homePcMacAddress})", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 2. PC & Online Services Grid (with Hide Inactive + Star Favorites)
        if (hasConfiguredUrl) {
            val coreServices = remember(settings.homeServerFavorites) {
                HOME_SERVER_SERVICES.filter { !it.isOptional && !it.isOnline && it.key !in settings.homeServerFavorites }
            }
            val optionalServices = remember(settings.homeServerFavorites, settings.homeServerHideInactive, snap) {
                HOME_SERVER_SERVICES.filter { svc ->
                    svc.isOptional &&
                        svc.key !in settings.homeServerFavorites &&
                        (!settings.homeServerHideInactive || snap?.ports?.get(svc.effectivePort(snap.qbitPort)) != "not-listening")
                }
            }
            val onlineServices = remember(settings.homeServerFavorites) {
                HOME_SERVER_SERVICES.filter { it.isOnline && it.key !in settings.homeServerFavorites }
            }

            MachinedCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("PC & Online Services", style = MaterialTheme.typography.titleSmall)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Hide inactive",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Switch(
                            checked = settings.homeServerHideInactive,
                            onCheckedChange = onSetHideInactive,
                            modifier = Modifier.testTag("home_hide_inactive_switch")
                        )
                    }
                }

                if (coreServices.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    ServiceCardGrid(
                        services = coreServices,
                        host = resolvedHost,
                        homeSnapshot = snap,
                        favorites = settings.homeServerFavorites,
                        onOpenUrl = onOpenUrl,
                        onToggleFavorite = onToggleFavorite
                    )
                }

                if (optionalServices.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "OPTIONAL SERVICES",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    ServiceCardGrid(
                        services = optionalServices,
                        host = resolvedHost,
                        homeSnapshot = snap,
                        favorites = settings.homeServerFavorites,
                        onOpenUrl = onOpenUrl,
                        onToggleFavorite = onToggleFavorite
                    )
                }

                if (onlineServices.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "ONLINE & MESH",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    ServiceCardGrid(
                        services = onlineServices,
                        host = resolvedHost,
                        homeSnapshot = snap,
                        favorites = settings.homeServerFavorites,
                        onOpenUrl = onOpenUrl,
                        onToggleFavorite = onToggleFavorite
                    )
                }
            }

            // 3. Live Application Summaries (qBittorrent, Jellyfin, Ollama, TorBox)
            if (snap != null && snap.apps.isNotEmpty()) {
                MachinedCard {
                    SectionHeader(title = "Live App Summaries", icon = Icons.Filled.Computer)
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        snap.apps.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                pair.forEach { widget ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        shape = MaterialTheme.shapes.medium,
                                        border = BorderStroke(
                                            1.dp,
                                            if (widget.isOk) MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)
                                            else MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Text(
                                                text = widget.title,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = widget.headline,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = widget.detail,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // 4. Collapsible PC Performance Monitor (polls only while expanded)
            MachinedCard {
                CollapsibleCardHeader(
                    title = "PC Performance",
                    subtitle = if (showPerf) {
                        if (homeState.performancePaused) "Paused" else "Live 5s polling"
                    } else {
                        "Tap to wake hardware monitor"
                    },
                    icon = Icons.Filled.Memory,
                    expanded = showPerf,
                    onToggle = { showPerf = !showPerf },
                    testTag = "toggle_home_perf_button",
                    trailingAction = if (showPerf) {
                        {
                            IconButton(
                                onClick = onTogglePerformancePause,
                                modifier = Modifier.testTag("pause_home_perf_button")
                            ) {
                                Icon(
                                    imageVector = if (homeState.performancePaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                                    contentDescription = if (homeState.performancePaused) "Resume polling" else "Pause polling",
                                    tint = MaterialTheme.colorScheme.tertiary
                                )
                            }
                        }
                    } else null
                )

                if (showPerf) {
                    Spacer(Modifier.height(10.dp))
                    val t = homeState.telemetry
                    if (!homeState.telemetryError.isNullOrBlank()) {
                        Text(homeState.telemetryError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                    if (t == null) {
                        Text(
                            text = "Waking Home PC monitor…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SummaryStatTile("CPU", formatPct(t.cpuPercent), Modifier.weight(1f))
                            SummaryStatTile(
                                "GPU",
                                listOfNotNull(
                                    t.gpuPercent?.let { "${it.toInt()}%" },
                                    t.gpuTempC?.let { "${it.toInt()}°C" }
                                ).joinToString(" · ").ifBlank { "—" },
                                Modifier.weight(1f)
                            )
                            SummaryStatTile("RAM", formatPct(t.ramPercent), Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SummaryStatTile(
                                "RAM Used",
                                if (t.ramUsedGiB != null && t.ramTotalGiB != null) {
                                    "${"%.1f".format(t.ramUsedGiB)}/${"%.0f".format(t.ramTotalGiB)}G"
                                } else "—",
                                Modifier.weight(1f)
                            )
                            SummaryStatTile(
                                "Net ↓/↑",
                                if (t.rxMbps != null) "${"%.1f".format(t.rxMbps)}/${"%.1f".format(t.txMbps ?: 0.0)}" else "—",
                                Modifier.weight(1f)
                            )
                            SummaryStatTile(
                                "Disk R/W",
                                if (t.readMBps != null) "${"%.1f".format(t.readMBps)}/${"%.1f".format(t.writeMBps ?: 0.0)}" else "—",
                                Modifier.weight(1f)
                            )
                        }
                        if (t.vramUsedMiB != null && t.vramTotalMiB != null && t.vramTotalMiB > 0.0) {
                            val ratio = (t.vramUsedMiB / t.vramTotalMiB).toFloat().coerceIn(0f, 1f)
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("VRAM", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    "${"%.1f".format(t.vramUsedMiB / 1024.0)} / ${"%.1f".format(t.vramTotalMiB / 1024.0)} GiB",
                                    style = MonoTextStyle
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { ratio },
                                modifier = Modifier.fillMaxWidth(),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (t.drives.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            t.drives.forEach { d ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(d.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                    Text(
                                        "${d.freeGiB?.let { "%.1f".format(it) } ?: "—"} / ${d.totalGiB?.let { "%.0f".format(it) } ?: "—"} GiB free",
                                        style = MonoTextStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 5. Collapsible My Devices (Tailscale Peers + Ping)
            if (snap != null) {
                MachinedCard {
                    CollapsibleCardHeader(
                        title = "Tailscale Peers (${snap.peers.size})",
                        subtitle = homeState.pingStatusText ?: "PC-to-peer connection status & ping",
                        icon = Icons.Filled.Router,
                        expanded = showPeers,
                        onToggle = { showPeers = !showPeers },
                        testTag = "toggle_home_peers_button"
                    )
                    if (showPeers) {
                        Spacer(Modifier.height(8.dp))
                        if (snap.peers.isEmpty()) {
                            Text(
                                text = "No other visible Tailscale peers reported.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                snap.peers.forEach { peer ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        shape = MaterialTheme.shapes.small,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(peer.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                                Text(
                                                    text = listOfNotNull(
                                                        peer.os.ifBlank { null },
                                                        peer.ip.ifBlank { null },
                                                        when (peer.online) {
                                                            true -> "Online"
                                                            false -> "Offline"
                                                            null -> null
                                                        },
                                                        peer.path.ifBlank { null }
                                                    ).joinToString(" · "),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            FilledTonalButton(
                                                onClick = { onPingPeer(peer) },
                                                enabled = homeState.pingingPeerIp == null && peer.ip.isNotBlank(),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("ping_peer_${peer.ip.replace('.', '_')}")
                                            ) {
                                                Text(if (homeState.pingingPeerIp == peer.ip) "..." else "Ping")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 6. Collapsible Network & Ports Inspector
            MachinedCard {
                CollapsibleCardHeader(
                    title = "Network & Ports",
                    subtitle = homeState.networkSnapshot?.let {
                        "${it.tcp.size} TCP · ${it.udp.size} UDP · ${it.connections.size} Conn"
                    } ?: "Inspect PC listeners and pin as shortcuts",
                    icon = Icons.Filled.Lan,
                    expanded = showNetwork,
                    onToggle = {
                        showNetwork = !showNetwork
                        if (showNetwork && homeState.networkSnapshot == null) {
                            onRefreshNetwork()
                        }
                    },
                    testTag = "toggle_home_network_button",
                    trailingAction = if (showNetwork) {
                        {
                            IconButton(
                                onClick = onRefreshNetwork,
                                enabled = !homeState.isLoadingNetwork,
                                modifier = Modifier.testTag("refresh_home_network_button")
                            ) {
                                if (homeState.isLoadingNetwork) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh network ports", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    } else null
                )

                if (showNetwork) {
                    Spacer(Modifier.height(10.dp))
                    if (!homeState.networkError.isNullOrBlank()) {
                        Text(homeState.networkError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                    val net = homeState.networkSnapshot
                    if (net != null) {
                        var mode by remember { mutableStateOf("tcp") }
                        var query by remember { mutableStateOf("") }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("tcp" to "TCP (${net.tcp.size})", "udp" to "UDP (${net.udp.size})", "connections" to "Conn (${net.connections.size})").forEach { (id, label) ->
                                FilterChip(
                                    selected = mode == id,
                                    onClick = { mode = id },
                                    label = { Text(label) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            label = { Text("Filter port, process, or IP") },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        val source = when (mode) {
                            "udp" -> net.udp
                            "connections" -> net.connections
                            else -> net.tcp
                        }
                        val q = query.trim().lowercase()
                        val filtered = remember(source, q) {
                            if (q.isBlank()) source.take(20)
                            else source.filter { r ->
                                "${r.port} ${r.app} ${r.pid} ${r.address} ${r.remote} ${r.state}".lowercase().contains(q)
                            }.take(20)
                        }
                        if (filtered.isEmpty()) {
                            Text("No matching endpoints.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                filtered.forEach { row ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        shape = MaterialTheme.shapes.small,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("${row.port} · ${row.app}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                                Text(
                                                    text = listOfNotNull(
                                                        row.address.ifBlank { null },
                                                        row.scope.ifBlank { null },
                                                        row.pid.takeIf { it.isNotBlank() }?.let { "PID $it" },
                                                        row.remote.takeIf { it.isNotBlank() }?.let { "→ $it:${row.remotePort}" }
                                                    ).joinToString(" · "),
                                                    style = MonoTextStyle,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (mode == "tcp" && row.scope != "loopback" && row.port in 1..65535) {
                                                IconButton(
                                                    onClick = {
                                                        onAddPortShortcut(
                                                            "${row.app} · ${row.port}",
                                                            "Home PC :${row.port}",
                                                            "http://{host}:${row.port}"
                                                        )
                                                    }
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Add,
                                                        contentDescription = "Add port ${row.port} as shortcut",
                                                        tint = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ServiceCardGrid(
    services: List<HomeServerServiceDef>,
    host: String,
    homeSnapshot: HomeServerClient.HomeSnapshot?,
    favorites: Set<String>,
    onOpenUrl: (String, String) -> Unit,
    onToggleFavorite: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        services.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                pair.forEach { svc ->
                    val effectivePort = svc.effectivePort(homeSnapshot?.qbitPort)
                    val portState = effectivePort?.let { homeSnapshot?.ports?.get(it) }
                    val url = svc.resolveUrl(host, homeSnapshot?.qbitPort)
                    val isFav = svc.key in favorites
                    val dotColor = when (portState) {
                        "listening" -> MaterialTheme.colorScheme.secondary
                        "loopback" -> MaterialTheme.colorScheme.tertiary
                        "not-listening" -> MaterialTheme.colorScheme.outline
                        else -> if (svc.fixedUrl != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    }
                    val statusLabel = when (portState) {
                        "listening" -> "Listening"
                        "loopback" -> "PC only"
                        "not-listening" -> if (effectivePort == 5252) "Open" else "Inactive"
                        else -> effectivePort?.let { ":$it" } ?: "Web"
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(
                            1.dp,
                            if (portState == "listening") MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 82.dp)
                            .clickable(enabled = url != null) {
                                if (url != null) onOpenUrl(url, svc.title)
                            }
                            .testTag("home_service_${svc.key.replace(':', '_')}")
                    ) {
                        Column(modifier = Modifier.padding(start = 10.dp, top = 6.dp, end = 2.dp, bottom = 10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = svc.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { onToggleFavorite(svc.key) },
                                    modifier = Modifier.testTag("fav_service_${svc.key.replace(':', '_')}")
                                ) {
                                    Icon(
                                        imageVector = if (isFav) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                        contentDescription = if (isFav) "Unpin ${svc.title}" else "Pin ${svc.title}",
                                        tint = if (isFav) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Text(
                                text = svc.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(end = 8.dp)
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                )
                                Text(
                                    text = statusLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (portState == "listening") MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun SummaryStatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CollapsibleCardHeader(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    expanded: Boolean,
    onToggle: () -> Unit,
    testTag: String,
    trailingAction: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .clickable(onClick = onToggle)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            trailingAction?.invoke()
            IconButton(onClick = onToggle, modifier = Modifier.testTag(testTag)) {
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Collapse $title" else "Expand $title"
                )
            }
        }
    }
}

private fun formatPct(value: Double?): String =
    if (value != null && value.isFinite()) "${value.toInt()}%" else "—"
