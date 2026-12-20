package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.theme.MonoTextStyle

data class OpenSourceCredit(
    val id: String,
    val name: String,
    val authors: String,
    val license: String,
    val licenseGroup: String,
    val role: String,
    val url: String
)

private val OPEN_SOURCE_CREDITS = listOf(
    OpenSourceCredit(
        id = "moonlight_android",
        name = "Moonlight Android",
        authors = "Cameron Gutman & Moonlight Stream Contributors",
        license = "GPL-3.0",
        licenseGroup = "GPL",
        role = "GameStream / Sunshine streaming protocol, PIN pairing flow, and Android client design.",
        url = "https://github.com/moonlight-stream/moonlight-android"
    ),
    OpenSourceCredit(
        id = "moonlight_vplus_artemis",
        name = "Moonlight V+ / Artemis",
        authors = "ClassicOldSong & Community Fork Contributors",
        license = "GPL-3.0",
        licenseGroup = "GPL",
        role = "Inspiration for Moonlight V+ controls: Background Play, Adaptive Bitrate, Virtual Display, Frame Pacing, and Stats HUD.",
        url = "https://github.com/ClassicOldSong/moonlight-android"
    ),
    OpenSourceCredit(
        id = "sunshine_apollo",
        name = "Sunshine & Apollo / Vibepollo",
        authors = "LizardByte, ClassicOldSong & Contributors",
        license = "GPL-3.0",
        licenseGroup = "GPL",
        role = "Self-hosted low-latency PC streaming server, Web UI, and automatic virtual display host.",
        url = "https://github.com/LizardByte/Sunshine"
    ),
    OpenSourceCredit(
        id = "jellyfin",
        name = "Jellyfin",
        authors = "Jellyfin Contributors",
        license = "GPL-2.0",
        licenseGroup = "GPL",
        role = "Free-software media server integrated in DockLink's Home PC dashboard and browser bookmarks.",
        url = "https://github.com/jellyfin/jellyfin"
    ),
    OpenSourceCredit(
        id = "scrcpy",
        name = "scrcpy",
        authors = "Romain Vimont (Genymobile) & Contributors",
        license = "Apache-2.0",
        licenseGroup = "APACHE",
        role = "Android mirroring, virtual display, remote camera, audio, and UHID input architecture.",
        url = "https://github.com/Genymobile/scrcpy"
    ),
    OpenSourceCredit(
        id = "tailscale",
        name = "Tailscale",
        authors = "Tailscale Inc. & WireGuard Contributors",
        license = "BSD-3-Clause",
        licenseGroup = "BSD_MIT",
        role = "WireGuard mesh Tailnet, MagicDNS (*.ts.net) routing, and peer status integration.",
        url = "https://github.com/tailscale/tailscale"
    ),
    OpenSourceCredit(
        id = "headscale",
        name = "Headscale",
        authors = "Juan Font & Headscale Contributors",
        license = "BSD-3-Clause",
        licenseGroup = "BSD_MIT",
        role = "Open-source self-hosted Tailscale control server supported in Embedded Tailnet settings.",
        url = "https://github.com/juanfont/headscale"
    ),
    OpenSourceCredit(
        id = "shizuku",
        name = "Shizuku",
        authors = "RikkaApps & Contributors",
        license = "Apache-2.0",
        licenseGroup = "APACHE",
        role = "Local privileged Android API bridge for non-root display and device link operations.",
        url = "https://github.com/RikkaApps/Shizuku"
    ),
    OpenSourceCredit(
        id = "nanohttpd",
        name = "NanoHTTPD",
        authors = "NanoHTTPD Contributors",
        license = "BSD-3-Clause",
        licenseGroup = "BSD_MIT",
        role = "Embedded lightweight HTTP server powering DockLink's Local Web Hub.",
        url = "https://github.com/NanoHttpd/nanohttpd"
    ),
    OpenSourceCredit(
        id = "bouncycastle",
        name = "Bouncy Castle Crypto APIs",
        authors = "Legion of the Bouncy Castle Inc.",
        license = "MIT",
        licenseGroup = "BSD_MIT",
        role = "X.509 certificates and RSA cryptography for Wireless ADB TLS and Sunshine pairing.",
        url = "https://github.com/bcgit/bc-java"
    ),
    OpenSourceCredit(
        id = "zxing",
        name = "ZXing (Zebra Crossing)",
        authors = "ZXing Authors",
        license = "Apache-2.0",
        licenseGroup = "APACHE",
        role = "QR code matrix generation for instant Web Hub Auto-PIN browser pairing.",
        url = "https://github.com/zxing/zxing"
    ),
    OpenSourceCredit(
        id = "okhttp",
        name = "OkHttp",
        authors = "Square, Inc.",
        license = "Apache-2.0",
        licenseGroup = "APACHE",
        role = "HTTP/HTTPS client for Home Server telemetry, Sunshine pairing, and Tailnet proxy routing.",
        url = "https://github.com/square/okhttp"
    ),
    OpenSourceCredit(
        id = "androidx_kotlin",
        name = "AndroidX, Jetpack Compose & Kotlin",
        authors = "Google LLC & JetBrains s.r.o.",
        license = "Apache-2.0",
        licenseGroup = "APACHE",
        role = "Jetpack Compose Material 3, Room, DataStore, Navigation, WebKit, Play Feature Delivery, and Kotlin Coroutines.",
        url = "https://github.com/androidx/androidx"
    )
)

@Composable
fun OpenSourceLicensesDialog(
    onOpenUrl: (url: String, title: String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedFilter by remember { mutableStateOf("ALL") }
    var showGplTermsSummary by remember { mutableStateOf(false) }

    val filtered = remember(selectedFilter) {
        if (selectedFilter == "ALL") OPEN_SOURCE_CREDITS
        else OPEN_SOURCE_CREDITS.filter { it.licenseGroup == selectedFilter }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 680.dp)
                .testTag("open_source_licenses_dialog")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Gavel,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.licenses_dialog_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("licenses_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.action_close)
                        )
                    }
                }

                // GPLv3 License Notice Banner
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VerifiedUser,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.licenses_gpl_banner_title),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            text = stringResource(R.string.licenses_gpl_banner_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (showGplTermsSummary) {
                            Text(
                                text = "SPDX-License-Identifier: GPL-3.0-or-later\n" +
                                    "Key obligations: preserve copyright and license notices, provide corresponding source code for GPLv3-covered modules, state significant changes, and distribute derivative works under compatible GPLv3 terms without warranty.",
                                style = MonoTextStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { showGplTermsSummary = !showGplTermsSummary },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("licenses_toggle_gpl_text")
                            ) {
                                Text(if (showGplTermsSummary) "Hide GPLv3 Summary" else "GPLv3 Summary")
                            }
                            OutlinedButton(
                                onClick = { onOpenUrl("https://www.gnu.org/licenses/gpl-3.0.html", "GNU GPLv3") },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("licenses_open_gnu_org")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Full GPLv3")
                            }
                        }
                    }
                }

                // Filter Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "ALL" to "All (${OPEN_SOURCE_CREDITS.size})",
                        "GPL" to "GPLv3 / GPLv2",
                        "APACHE" to "Apache 2.0",
                        "BSD_MIT" to "BSD / MIT"
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = selectedFilter == key,
                            onClick = { selectedFilter = key },
                            label = { Text(label) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("licenses_filter_${key.lowercase()}")
                        )
                    }
                }

                // Credits List
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.id }) { credit ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = credit.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TelemetryPill(
                                        label = credit.license,
                                        dotColor = when (credit.licenseGroup) {
                                            "GPL" -> MaterialTheme.colorScheme.secondary
                                            "APACHE" -> MaterialTheme.colorScheme.primary
                                            else -> MaterialTheme.colorScheme.tertiary
                                        }
                                    )
                                }
                                Text(
                                    text = credit.authors,
                                    style = MonoTextStyle,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = credit.role,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(2.dp))
                                OutlinedButton(
                                    onClick = { onOpenUrl(credit.url, credit.name) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("license_open_${credit.id}")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("View Source & License", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
