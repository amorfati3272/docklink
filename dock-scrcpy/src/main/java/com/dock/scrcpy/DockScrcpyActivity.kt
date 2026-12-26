package com.dock.scrcpy

import android.os.Bundle
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.adb.AdbKeyManager
import com.example.core.adb.AdbTcpClient
import com.example.core.model.AudioSourceType
import com.example.core.model.RemoteMode
import com.example.core.model.StreamConfig
import com.example.core.scrcpy.ScrcpySessionClient
import com.example.ui.icons.DucklingLaunchSplash
import com.example.ui.icons.DucklingMascotVariant
import kotlinx.coroutines.launch

private val DockScrcpyColors = darkColorScheme(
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

class DockScrcpyActivity : ComponentActivity() {
    private lateinit var adbClient: AdbTcpClient
    private lateinit var scrcpyClient: ScrcpySessionClient

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val keyManager = AdbKeyManager(applicationContext)
        adbClient = AdbTcpClient(keyManager)
        scrcpyClient = ScrcpySessionClient(adbClient, applicationContext)

        setContent {
            MaterialTheme(colorScheme = DockScrcpyColors) {
                Box(modifier = Modifier.fillMaxSize()) {
                    DockScrcpyScreen(adbClient = adbClient, scrcpyClient = scrcpyClient)
                    DucklingLaunchSplash(
                        variant = DucklingMascotVariant.DOCK_SCRCPY,
                        appLabel = stringResource(R.string.app_name)
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        scrcpyClient.close()
        adbClient.disconnect()
        super.onDestroy()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DockScrcpyScreen(
    adbClient: AdbTcpClient,
    scrcpyClient: ScrcpySessionClient
) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("dock_prefs", android.content.Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    val telemetry by scrcpyClient.telemetry.collectAsStateWithLifecycle()
    val connectedEndpoint by adbClient.connectedEndpoint.collectAsStateWithLifecycle()

    var host by rememberSaveable { mutableStateOf(prefs.getString("last_host", "192.168.1.") ?: "192.168.1.") }
    var portText by rememberSaveable { mutableStateOf(prefs.getString("last_port", "5555") ?: "5555") }
    LaunchedEffect(host, portText) {
        prefs.edit().putString("last_host", host).putString("last_port", portText).apply()
    }
    var modeId by rememberSaveable { mutableStateOf(RemoteMode.MIRROR.id) }
    var audioSourceId by rememberSaveable { mutableStateOf(AudioSourceType.OUTPUT.id) }
    var audioBufferMs by rememberSaveable { mutableIntStateOf(50) }
    var deviceBadge by rememberSaveable { mutableStateOf("") }
    val logs = remember { mutableStateListOf<String>() }

    val selectedMode = RemoteMode.entries.firstOrNull { it.id == modeId } ?: RemoteMode.MIRROR
    val selectedAudioSource = AudioSourceType.entries.firstOrNull { it.id == audioSourceId } ?: AudioSourceType.OUTPUT
    val scrcpyModes = remember {
        listOf(
            RemoteMode.MIRROR,
            RemoteMode.VIRTUAL_DISPLAY,
            RemoteMode.GAME_MODE,
            RemoteMode.REMOTE_CAM,
            RemoteMode.MIC_AUDIO
        )
    }

    val appendLog: (String) -> Unit = { line ->
        scope.launch {
            logs.add(0, line)
            if (logs.size > 30) logs.removeAt(logs.lastIndex)
        }
    }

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
                text = deviceBadge.ifBlank { stringResource(R.string.scrcpy_subtitle) },
                style = MaterialTheme.typography.bodySmall,
                color = if (!connectedEndpoint.isNullOrBlank()) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Live video viewport
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                AndroidView(
                    factory = { ctx ->
                        SurfaceView(ctx).apply {
                            holder.addCallback(object : SurfaceHolder.Callback {
                                override fun surfaceCreated(holder: SurfaceHolder) {
                                    scrcpyClient.attachSurface(holder.surface)
                                }
                                override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                                    scrcpyClient.attachSurface(holder.surface)
                                }
                                override fun surfaceDestroyed(holder: SurfaceHolder) {
                                    scrcpyClient.attachSurface(null)
                                }
                            })
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
                if (!telemetry.isStreaming) {
                    Text(
                        text = telemetry.statusDetail.ifBlank { stringResource(R.string.status_idle) },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }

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
                            modifier = Modifier.weight(1.7f).testTag("scrcpy_host_input")
                        )
                        OutlinedTextField(
                            value = portText,
                            onValueChange = { portText = it.filter(Char::isDigit).take(5) },
                            label = { Text(stringResource(R.string.adb_port_label)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(0.9f).testTag("scrcpy_port_input")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        scrcpyModes.forEach { mode ->
                            FilterChip(
                                selected = selectedMode == mode,
                                onClick = { modeId = mode.id },
                                label = { Text(mode.shortLabel) },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("scrcpy_mode_${mode.id}")
                            )
                        }
                    }

                    if (selectedMode == RemoteMode.MIC_AUDIO) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AudioSourceType.entries.forEach { src ->
                                FilterChip(
                                    selected = selectedAudioSource == src,
                                    onClick = { audioSourceId = src.id },
                                    label = { Text(src.label) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.audio_delay_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StreamConfig.AUDIO_BUFFER_PRESETS_MS.forEach { ms ->
                                FilterChip(
                                    selected = audioBufferMs == ms,
                                    onClick = { audioBufferMs = ms },
                                    label = { Text(stringResource(R.string.audio_delay_ms_fmt, ms)) },
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("scrcpy_delay_$ms")
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            if (telemetry.isStreaming) {
                                scrcpyClient.stopSession()
                            } else {
                                val targetHost = host.trim()
                                val targetPort = portText.toIntOrNull()?.coerceIn(1, 65535) ?: 5555
                                val cfg = StreamConfig(
                                    mode = selectedMode,
                                    audioSource = selectedAudioSource,
                                    audioBufferMs = audioBufferMs
                                )
                                scope.launch {
                                    if (!adbClient.isConnected()) {
                                        appendLog("Connecting ADB to $targetHost:$targetPort…")
                                        adbClient.connect(targetHost, targetPort).onSuccess {
                                            val info = adbClient.fetchDeviceTelemetry()
                                            deviceBadge = info.deviceSummary()
                                            appendLog("Connected: ${deviceBadge.ifBlank { "$targetHost:$targetPort" }}")
                                        }.onFailure { err ->
                                            appendLog("ADB connect failed: ${err.message}")
                                        }
                                    }
                                    scrcpyClient.startSession(
                                        host = targetHost,
                                        config = cfg,
                                        onLog = appendLog
                                    )
                                }
                            }
                        },
                        colors = if (telemetry.isStreaming) ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error
                        ) else ButtonDefaults.buttonColors(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("scrcpy_start_stop_btn")
                    ) {
                        Text(
                            text = if (telemetry.isStreaming) stringResource(R.string.stop_stream_btn) else stringResource(R.string.start_stream_btn),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (logs.isNotEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.session_log_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        logs.take(10).forEach { line ->
                            Text(
                                text = line,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
