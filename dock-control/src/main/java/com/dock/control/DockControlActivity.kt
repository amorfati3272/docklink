package com.dock.control

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.adb.AdbKeyManager
import com.example.core.adb.AdbTcpClient
import com.example.core.link.WifiAudioBridge
import com.example.core.link.WifiAudioConfig
import com.example.core.link.WifiAudioPacketCodec
import com.example.core.link.WifiAudioRole
import com.example.ui.icons.DucklingLaunchSplash
import com.example.ui.icons.DucklingMascotVariant
import kotlinx.coroutines.launch

private val DockControlColors = darkColorScheme(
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

class DockControlActivity : ComponentActivity() {
    private lateinit var adbClient: AdbTcpClient
    private lateinit var wifiAudioBridge: WifiAudioBridge

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val keyManager = AdbKeyManager(applicationContext)
        adbClient = AdbTcpClient(keyManager)
        wifiAudioBridge = WifiAudioBridge(applicationContext)

        setContent {
            MaterialTheme(colorScheme = DockControlColors) {
                Box(modifier = Modifier.fillMaxSize()) {
                    DockControlScreen(adbClient = adbClient, wifiAudioBridge = wifiAudioBridge)
                    DucklingLaunchSplash(
                        variant = DucklingMascotVariant.DOCK_CONTROL,
                        appLabel = stringResource(R.string.app_name)
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        wifiAudioBridge.release()
        adbClient.disconnect()
        super.onDestroy()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DockControlScreen(
    adbClient: AdbTcpClient,
    wifiAudioBridge: WifiAudioBridge
) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("dock_prefs", android.content.Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    val endpoint by adbClient.connectedEndpoint.collectAsStateWithLifecycle()
    val audioState by wifiAudioBridge.state.collectAsStateWithLifecycle()

    var host by rememberSaveable { mutableStateOf(prefs.getString("last_host", "192.168.1.") ?: "192.168.1.") }
    var portText by rememberSaveable { mutableStateOf(prefs.getString("last_port", "5555") ?: "5555") }
    LaunchedEffect(host, portText) {
        prefs.edit().putString("last_host", host).putString("last_port", portText).apply()
    }
    var textDraft by rememberSaveable { mutableStateOf("") }
    var statusText by rememberSaveable { mutableStateOf("") }
    var detectedSummary by rememberSaveable { mutableStateOf("") }
    var delayMs by rememberSaveable { mutableIntStateOf(WifiAudioPacketCodec.DEFAULT_DELAY_MS) }
    val offlineLabel = stringResource(R.string.status_offline)
    val connected = !endpoint.isNullOrBlank()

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
                text = if (connected && detectedSummary.isNotBlank()) detectedSummary else stringResource(R.string.control_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = if (connected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
            )

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = host,
                            onValueChange = { host = it },
                            label = { Text(stringResource(R.string.host_ip_label)) },
                            singleLine = true,
                            modifier = Modifier.weight(1.7f).testTag("control_host_input")
                        )
                        OutlinedTextField(
                            value = portText,
                            onValueChange = { portText = it.filter(Char::isDigit).take(5) },
                            label = { Text(stringResource(R.string.adb_port_label)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(0.9f).testTag("control_port_input")
                        )
                    }
                    Button(
                        onClick = {
                            if (connected) {
                                adbClient.disconnect()
                                detectedSummary = ""
                                statusText = offlineLabel
                            } else {
                                val p = portText.toIntOrNull()?.coerceIn(1, 65535) ?: 5555
                                statusText = "Connecting to $host:$p…"
                                scope.launch {
                                    val res = adbClient.connect(host.trim(), p)
                                    res.onSuccess {
                                        val telemetry = adbClient.fetchDeviceTelemetry()
                                        detectedSummary = telemetry.deviceSummary()
                                        statusText = "Connected · ${detectedSummary.ifBlank { "$host:$p" }}"
                                    }.onFailure { err ->
                                        statusText = err.message ?: "Connection failed"
                                    }
                                }
                            }
                        },
                        colors = if (connected) ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error
                        ) else ButtonDefaults.buttonColors(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("control_connect_btn")
                    ) {
                        Text(
                            text = if (connected) stringResource(R.string.disconnect_btn) else stringResource(R.string.connect_btn),
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (statusText.isNotBlank()) {
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // D-Pad & quick keys
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val sendKey: (Int) -> Unit = { code ->
                        scope.launch { adbClient.injectKeyEvent(code) }
                    }
                    OutlinedButton(onClick = { sendKey(19) }, enabled = connected, modifier = Modifier.heightIn(min = 48.dp).testTag("dpad_up")) {
                        Text(stringResource(R.string.dpad_up))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = { sendKey(21) }, enabled = connected, modifier = Modifier.heightIn(min = 48.dp).testTag("dpad_left")) {
                            Text(stringResource(R.string.dpad_left))
                        }
                        Button(onClick = { sendKey(23) }, enabled = connected, modifier = Modifier.heightIn(min = 48.dp).testTag("dpad_ok")) {
                            Text(stringResource(R.string.dpad_ok), fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(onClick = { sendKey(22) }, enabled = connected, modifier = Modifier.heightIn(min = 48.dp).testTag("dpad_right")) {
                            Text(stringResource(R.string.dpad_right))
                        }
                    }
                    OutlinedButton(onClick = { sendKey(20) }, enabled = connected, modifier = Modifier.heightIn(min = 48.dp).testTag("dpad_down")) {
                        Text(stringResource(R.string.dpad_down))
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            4 to R.string.key_back,
                            3 to R.string.key_home,
                            187 to R.string.key_recents,
                            24 to R.string.key_vol_up,
                            25 to R.string.key_vol_down,
                            164 to R.string.key_mute,
                            26 to R.string.key_power
                        ).forEach { (keyCode, labelRes) ->
                            FilterChip(
                                selected = false,
                                enabled = connected,
                                onClick = { sendKey(keyCode) },
                                label = { Text(stringResource(labelRes)) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = textDraft,
                            onValueChange = { textDraft = it },
                            enabled = connected,
                            label = { Text(stringResource(R.string.send_text_label)) },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("control_text_input")
                        )
                        Spacer(Modifier.width(8.dp))
                        Button(
                            enabled = connected && textDraft.isNotBlank(),
                            onClick = {
                                val toSend = textDraft
                                textDraft = ""
                                scope.launch { adbClient.injectSafeText(toSend) }
                            },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("control_send_text_btn")
                        ) {
                            Text(stringResource(R.string.send_btn))
                        }
                    }
                }
            }

            // Wi-Fi Audio Receiver + Delay
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.wifi_audio_section),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "${audioState.localIp.ifBlank { "UDP" }}:${audioState.port} · ${audioState.statusDetail}",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.audio_delay_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        WifiAudioPacketCodec.DELAY_PRESETS_MS.forEach { preset ->
                            FilterChip(
                                selected = (if (audioState.isActive) audioState.delayMs else delayMs) == preset,
                                onClick = {
                                    delayMs = preset
                                    wifiAudioBridge.setDelayMs(preset)
                                },
                                label = { Text(stringResource(R.string.audio_delay_ms_fmt, preset)) },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("control_audio_delay_$preset")
                            )
                        }
                    }
                    Button(
                        onClick = {
                            if (audioState.isActive || audioState.isStarting) {
                                wifiAudioBridge.stop()
                            } else {
                                wifiAudioBridge.startReceiver(
                                    WifiAudioConfig(
                                        role = WifiAudioRole.RECEIVE,
                                        delayMs = delayMs
                                    )
                                )
                            }
                        },
                        colors = if (audioState.isActive) ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error
                        ) else ButtonDefaults.buttonColors(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("control_wifi_audio_btn")
                    ) {
                        Text(
                            text = if (audioState.isActive) stringResource(R.string.stop_rx_btn) else stringResource(R.string.start_rx_btn),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
