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
import com.example.ui.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import com.example.ui.icons.filled.Gavel
import com.example.ui.icons.filled.VerifiedUser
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
        role = "Supported external app & protocol reference for GameStream / Sunshine pairing and streaming.",
        url = "https://github.com/moonlight-stream/moonlight-android"
    ),
    OpenSourceCredit(
        id = "moonlight_vplus_artemis",
        name = "Moonlight V+ / Artemis",
        authors = "ClassicOldSong & Community Fork Contributors",
        license = "GPL-3.0",
        licenseGroup = "GPL",
        role = "Fork inspiration for Background Play, Adaptive Bitrate, Virtual Display, Frame Pacing, and Stats HUD.",
        url = "https://github.com/ClassicOldSong/moonlight-android"
    ),
    OpenSourceCredit(
        id = "sunshine_apollo",
        name = "Sunshine & Apollo / Vibepollo",
        authors = "LizardByte, ClassicOldSong & Contributors",
        license = "GPL-3.0",
        licenseGroup = "GPL",
        role = "Self-hosted low-latency PC streaming host, Web UI, and virtual display integration.",
        url = "https://github.com/LizardByte/Sunshine"
    ),
    OpenSourceCredit(
        id = "avnc",
        name = "AVNC",
        authors = "Gaurav Ujjwal & Contributors",
        license = "GPL-3.0",
        licenseGroup = "GPL",
        role = "Open-source Android VNC client supported as a pickable external app launcher.",
        url = "https://github.com/gujjwal00/avnc"
    ),
    OpenSourceCredit(
        id = "bvnc_multivnc",
        name = "bVNC Free & MultiVNC",
        authors = "iordan iordanov, Christian Beier & Contributors",
        license = "GPL-2.0 / GPL-3.0",
        licenseGroup = "GPL",
        role = "Open-source Android VNC apps supported alongside DockLink's clean-room RFB client.",
        url = "https://github.com/iiordanov/remote-desktop-clients"
    ),
    OpenSourceCredit(
        id = "freerdp_afreerdp",
        name = "FreeRDP & aFreeRDP",
        authors = "FreeRDP Contributors",
        license = "Apache-2.0",
        licenseGroup = "APACHE",
        role = "Open-source RDP specification reference & Android client supported under Windows RD.",
        url = "https://github.com/FreeRDP/FreeRDP"
    ),
    OpenSourceCredit(
        id = "rustdesk",
        name = "RustDesk",
        authors = "RustDesk Authors",
        license = "AGPL-3.0",
        licenseGroup = "MPL_AGPL",
        role = "Open-source remote desktop app & Web client supported via rustdesk:// intents and TCP port checks.",
        url = "https://github.com/rustdesk/rustdesk"
    ),
    OpenSourceCredit(
        id = "xpra",
        name = "Xpra & Xpra-HTML5",
        authors = "Antoine Martin & Xpra Contributors",
        license = "GPL-2.0 / MPL-2.0",
        licenseGroup = "GPL",
        role = "Rootless X11/desktop HTML5 streamer launched inside DockLink's Built-in Browser via HTTP/HTTPS.",
        url = "https://github.com/Xpra-org/xpra"
    ),
    OpenSourceCredit(
        id = "selkies",
        name = "Selkies (WebRTC)",
        authors = "Selkies Project Contributors",
        license = "Apache-2.0",
        licenseGroup = "APACHE",
        role = "Browser-native GStreamer WebRTC desktop streamer opened in DockLink's Built-in Browser.",
        url = "https://github.com/selkies-project/selkies"
    ),
    OpenSourceCredit(
        id = "deskflow",
        name = "Deskflow (Synergy / Input Leap)",
        authors = "Deskflow, Input Leap & Synergy Contributors",
        license = "GPL-2.0",
        licenseGroup = "GPL",
        role = "Software KVM keyboard/mouse sharing protocol; DockLink implements a clean-room Kotlin TCP :24800 client.",
        url = "https://github.com/deskflow/deskflow"
    ),
    OpenSourceCredit(
        id = "nomachine",
        name = "NoMachine NX",
        authors = "NoMachine S.a r.l.",
        license = "Proprietary (External App)",
        licenseGroup = "OTHER",
        role = "Proprietary NX desktop client & Web Player (:4443) launched separately as an installed app or URL — zero binaries bundled.",
        url = "https://www.nomachine.com"
    ),
    OpenSourceCredit(
        id = "steam_link",
        name = "Steam Link / Steam Remote Play",
        authors = "Valve Corporation",
        license = "Proprietary (External App)",
        licenseGroup = "OTHER",
        role = "Proprietary Steam Remote Play client (uses zlib-licensed SDL upstream) launched separately via Android intents + clean-room :27036 probe; zero Valve SDK binaries bundled. Steam Big Picture can also stream embedded via Moonlight/Sunshine.",
        url = "https://store.steampowered.com/app/353380/Steam_Link/"
    ),
    OpenSourceCredit(
        id = "wireguard_android",
        name = "WireGuard",
        authors = "Jason A. Donenfeld & WireGuard Contributors",
        license = "GPL-2.0 / Apache-2.0",
        licenseGroup = "GPL",
        role = "Supported external WireGuard app & encrypted peer routing alongside DockLink's tunnel manager.",
        url = "https://git.zx2c4.com/wireguard-android"
    ),
    OpenSourceCredit(
        id = "syncthing",
        name = "Syncthing & Syncthing-Fork",
        authors = "The Syncthing Authors & Catfriend1",
        license = "MPL-2.0",
        licenseGroup = "MPL_AGPL",
        role = "Decentralized folder sync controlled via REST API and external Android launcher.",
        url = "https://github.com/syncthing/syncthing"
    ),
    OpenSourceCredit(
        id = "jellyfin",
        name = "Jellyfin",
        authors = "Jellyfin Contributors",
        license = "GPL-2.0",
        licenseGroup = "GPL",
        role = "Self-hosted media server linked in Hub Home Server telemetry and self-hosted shortcuts.",
        url = "https://github.com/jellyfin/jellyfin"
    ),
    OpenSourceCredit(
        id = "immich",
        name = "Immich",
        authors = "Immich Contributors",
        license = "AGPL-3.0",
        licenseGroup = "MPL_AGPL",
        role = "Self-hosted photo and video backup service linked in Hub self-hosted shortcuts.",
        url = "https://github.com/immich-app/immich"
    ),
    OpenSourceCredit(
        id = "home_assistant",
        name = "Home Assistant",
        authors = "Home Assistant Contributors",
        license = "Apache-2.0",
        licenseGroup = "APACHE",
        role = "Open-source home automation platform linked in Hub self-hosted shortcuts.",
        url = "https://github.com/home-assistant/core"
    ),
    OpenSourceCredit(
        id = "termux_openssh",
        name = "OpenSSH & Termux",
        authors = "OpenBSD Project & Termux Contributors",
        license = "BSD / GPL-3.0",
        licenseGroup = "BSD_MIT",
        role = "External terminal/SSH ecosystem alongside DockLink's clean-room SSH, SFTP, FTP & WebDAV tools.",
        url = "https://github.com/termux/termux-app"
    ),
    OpenSourceCredit(
        id = "scrcpy",
        name = "scrcpy",
        authors = "Romain Vimont (Genymobile) & Contributors",
        license = "Apache-2.0",
        licenseGroup = "APACHE",
        role = "Android mirroring, virtual display, remote camera, audio, and UHID input protocol.",
        url = "https://github.com/Genymobile/scrcpy"
    ),
    OpenSourceCredit(
        id = "tailscale",
        name = "Tailscale",
        authors = "Tailscale Inc. & Contributors",
        license = "BSD-3-Clause",
        licenseGroup = "BSD_MIT",
        role = "Mesh Tailnet, MagicDNS (*.ts.net) routing, and external Tailscale client integration.",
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
        role = "Bundled Apache-2.0 local privileged Android API bridge for non-root display and device link operations.",
        url = "https://github.com/RikkaApps/Shizuku"
    ),
    OpenSourceCredit(
        id = "conscrypt",
        name = "Conscrypt",
        authors = "Google LLC",
        license = "Apache-2.0",
        licenseGroup = "APACHE",
        role = "Bundled TLS / exportKeyingMaterial provider for Android 11+ Wireless Debugging SPAKE2+ pairing.",
        url = "https://github.com/google/conscrypt"
    ),
    OpenSourceCredit(
        id = "okhttp",
        name = "OkHttp",
        authors = "Square, Inc.",
        license = "Apache-2.0",
        licenseGroup = "APACHE",
        role = "Bundled HTTP/HTTPS client for Home Server telemetry, Sunshine pairing, Syncthing & Tailnet requests.",
        url = "https://github.com/square/okhttp"
    ),
    OpenSourceCredit(
        id = "androidx_kotlin",
        name = "AndroidX, Jetpack Compose & Kotlin",
        authors = "Google LLC & JetBrains s.r.o.",
        license = "Apache-2.0",
        licenseGroup = "APACHE",
        role = "Bundled Jetpack Compose Material 3, Room, DataStore, Navigation, WebKit, Wear OS & Kotlin Coroutines.",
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
                                text = "Bundled APK dependencies: Apache-2.0 & Google SDK only (zero GPL/AGPL code or native .so binaries compiled in).\n" +
                                    "Built-in protocol clients (Web Hub, QR, VNC, RDP, Moonlight, WireGuard, Syncthing, SSH/SFTP/FTP/WebDAV) are clean-room Kotlin over standard sockets/HTTP; external GPL/AGPL/MPL apps launch as separate APKs via Android intents.",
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
                                Text(if (showGplTermsSummary) "Hide Details" else "Compliance Details")
                            }
                            OutlinedButton(
                                onClick = { onOpenUrl("https://www.gnu.org/licenses/gpl-3.0.html", "GNU GPLv3") },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("licenses_open_gnu_org")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("GNU GPLv3 Ref")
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
                        "APACHE" to "Apache 2.0",
                        "GPL" to "GPLv3 / GPLv2",
                        "MPL_AGPL" to "MPL / AGPL",
                        "BSD_MIT" to "BSD / MIT",
                        "OTHER" to "External / Prop."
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
