package com.dock.stream

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.icons.DucklingLaunchSplash
import com.example.ui.icons.DucklingMascotVariant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket

private val DockStreamColors = darkColorScheme(
    primary = Color(0xFFFFE46B),
    onPrimary = Color(0xFF231D0A),
    secondary = Color(0xFF6EE0B8),
    onSecondary = Color(0xFF0A241B),
    background = Color(0xFF111214),
    surface = Color(0xFF18191D),
    surfaceContainerHigh = Color(0xFF292B32),
    error = Color(0xFFF47B8A),
    onSurface = Color(0xFFF7F6F2),
    onSurfaceVariant = Color(0xFFA5A7B0)
)

private enum class StreamProtocol(val label: String, val port: Int, val uriScheme: String) {
    MOONLIGHT("Moonlight", 47989, "https"),
    RDP("FreeRDP", 3389, "rdp"),
    VNC("VNC", 5900, "vnc"),
    SUNSHINE("Sunshine", 47990, "https"),
    STEAM("Steam Link", 27036, "steamlink"),
    RUSTDESK("RustDesk", 21118, "rustdesk"),
    XPRA("Xpra", 14500, "http"),
    SELKIES("Selkies", 8080, "http")
}

class DockStreamActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(colorScheme = DockStreamColors) {
                Box(modifier = Modifier.fillMaxSize()) {
                    DockStreamScreen()
                    DucklingLaunchSplash(
                        variant = DucklingMascotVariant.DOCK_STREAM,
                        appLabel = stringResource(R.string.app_name)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DockStreamScreen() {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("dock_prefs", android.content.Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    var host by rememberSaveable { mutableStateOf(prefs.getString("last_host", "192.168.1.") ?: "192.168.1.") }
    LaunchedEffect(host) {
        prefs.edit().putString("last_host", host).apply()
    }
    var selectedName by rememberSaveable { mutableStateOf(StreamProtocol.MOONLIGHT.name) }
    var statusText by rememberSaveable { mutableStateOf("") }
    val protocol = StreamProtocol.entries.firstOrNull { it.name == selectedName } ?: StreamProtocol.MOONLIGHT

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.stream_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = host,
                        onValueChange = { host = it },
                        label = { Text(stringResource(R.string.host_ip_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("stream_host_input")
                    )

                    Text(
                        text = stringResource(R.string.protocol_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StreamProtocol.entries.forEach { proto ->
                            FilterChip(
                                selected = protocol == proto,
                                onClick = { selectedName = proto.name },
                                label = { Text(proto.label) },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("stream_proto_${proto.name.lowercase()}")
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val cleanHost = host.trim()
                            val url = when (protocol) {
                                StreamProtocol.MOONLIGHT, StreamProtocol.SUNSHINE -> "https://$cleanHost:47990"
                                StreamProtocol.RDP -> "rdp://full%20address=s:$cleanHost:${protocol.port}"
                                StreamProtocol.VNC -> "vnc://$cleanHost:${protocol.port}"
                                StreamProtocol.XPRA, StreamProtocol.SELKIES -> "http://$cleanHost:${protocol.port}"
                                StreamProtocol.STEAM -> "steamlink://$cleanHost"
                                StreamProtocol.RUSTDESK -> "rustdesk://$cleanHost"
                            }
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            }.onFailure { err ->
                                statusText = "No handler for ${protocol.label}: ${err.message}"
                            }
                        },
                        enabled = host.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("stream_launch_btn")
                    ) {
                        Text(
                            text = stringResource(R.string.launch_protocol_btn, protocol.label),
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            val cleanHost = host.trim()
                            statusText = "Checking $cleanHost:${protocol.port}…"
                            scope.launch {
                                val reachable = withContext(Dispatchers.IO) {
                                    runCatching {
                                        Socket().use { s ->
                                            s.connect(InetSocketAddress(cleanHost, protocol.port), 1500)
                                        }
                                        true
                                    }.getOrDefault(false)
                                }
                                statusText = if (reachable) {
                                    "$cleanHost:${protocol.port} (${protocol.label}) is reachable"
                                } else {
                                    "$cleanHost:${protocol.port} (${protocol.label}) did not respond"
                                }
                            }
                        },
                        enabled = host.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("stream_probe_btn")
                    ) {
                        Text(stringResource(R.string.probe_btn))
                    }

                    OutlinedButton(
                        onClick = {
                            val cleanHost = host.trim()
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://$cleanHost:47990")))
                            }.onFailure { err ->
                                statusText = err.message ?: "Unable to open Sunshine Web UI"
                            }
                        },
                        enabled = host.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("stream_sunshine_btn")
                    ) {
                        Text(stringResource(R.string.open_sunshine_btn))
                    }

                    Text(
                        text = statusText.ifBlank { stringResource(R.string.status_idle) },
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
