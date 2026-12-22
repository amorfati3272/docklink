package com.example.ui.screens

import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import com.example.data.DockSettings
import com.example.data.local.SessionLogEntity
import kotlinx.coroutines.*
import java.text.DateFormat
import java.util.Date

@Composable
internal fun SessionConnection(
    settings: DockSettings, adb: String?, moon: String?, steam: String?,
    logs: List<SessionLogEntity>, applyRoute: (String, String) -> Unit
) {
    var page by remember { mutableStateOf("") }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (name in listOf("Session", "Connection")) {
            OutlinedButton(onClick = { page = name }, modifier = Modifier.weight(1f)) { Text(name) }
        }
    }
    if (page.isEmpty()) return
    Dialog(onDismissRequest = { page = "" }) {
        Surface(shape = MaterialTheme.shapes.extraLarge) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row {
                    Text(page, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                    TextButton(onClick = { page = "" }) { Text("Close") }
                }
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (page == "Connection") ConnectionBody(settings, applyRoute)
                    else {
                        Text("ADB • " + (adb ?: "Offline"))
                        Text("Moonlight • " + (moon ?: "Idle"))
                        Text("Steam • " + (steam ?: "Idle"))
                        ControllerReadout()
                        HorizontalDivider()
                        Text("Recent activity", style = MaterialTheme.typography.titleMedium)
                        val time = remember { DateFormat.getTimeInstance(DateFormat.SHORT) }
                        if (logs.isEmpty()) Text("No activity recorded")
                        logs.sortedByDescending { it.timestampMs }.take(6).forEach {
                            Text(time.format(Date(it.timestampMs)) + "    " + it.category)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectionBody(settings: DockSettings, applyRoute: (String, String) -> Unit) {
    var service by remember { mutableStateOf("Moonlight") }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (name in listOf("Moonlight","VNC","RDP")) {
            FilterChip(selected = service == name, onClick = { service = name }, label = { Text(name) })
        }
    }
    val m = settings.moonlightVPlusConfig
    val v = settings.vncConfig
    val r = settings.freeRdpConfig
    val port = when (service) { "VNC" -> v.port; "RDP" -> r.port; else -> settings.sunshinePort }
    val current = when (service) { "VNC" -> v.hostRoute.id; "RDP" -> r.hostRoute.id; else -> m.hostRoute.id }
    val endpoints = when (service) {
        "VNC" -> listOf(v.lanHost,v.tailnetHost,v.wireguardHost)
        "RDP" -> listOf(r.lanHost,r.tailnetHost,r.wireguardHost)
        else -> listOf(settings.sunshineHost,m.tailnetHost,m.wireguardHost)
    }
    val routes = listOf("lan","tailnet","wireguard").zip(endpoints).filter { it.second.isNotBlank() }
    key(service, routes, port) {
        val scope = rememberCoroutineScope()
        var results by remember { mutableStateOf(emptyList<RouteCheck>()) }
        var job by remember { mutableStateOf<Job?>(null) }
        var expired by remember { mutableStateOf(false) }
        Text("Saved route • $current")
        Text("Compare saved addresses for the same device. TCP timing excludes DNS and cannot confirm sign-in or video.",
            style = MaterialTheme.typography.bodySmall)
        if (routes.isEmpty()) Text("Save a host in $service settings first.")
        else {
            routes.forEach { (id,host) ->
                Text("$id • $host", style = MaterialTheme.typography.titleSmall)
                results.find { it.route == id }?.let { result ->
                    val timing = if (result.successes == 0) "" else " • median ${result.medianMs} ms"
                    val spread = if (result.successes < 2) "" else " • variation ${result.variationMs} ms"
                    Text("${result.successes}/3 TCP connects$timing$spread")
                    if (result.error.isNotEmpty()) Text(result.error, color = MaterialTheme.colorScheme.error)
                }
            }
            Button(onClick = {
                if (job != null) job?.cancel()
                else {
                    results = emptyList()
                    expired = false
                    job = scope.launch {
                        try {
                            results = routes.map { (id, host) ->
                                async(Dispatchers.IO) { runInterruptible { RouteCheck.measure(id, host, port) } }
                            }.awaitAll()
                        } finally { job = null }
                    }
                }
            }) { Text(if (job == null) "Compare routes · port $port" else "Cancel") }
            LaunchedEffect(results) {
                if (results.isNotEmpty()) { delay(60_000); expired = true }
            }
            if (results.isNotEmpty()) {
                val best = RouteCheck.best(results,current)
                when {
                    expired -> Text("Results expired. Compare again.")
                    best == null -> Text("No reliable route. Check the service, network and VPN.")
                    else -> {
                        Text("Recommended • " + best.route)
                        if (best.route != current) OutlinedButton(onClick = { applyRoute(service,best.route) }) {
                            Text("Save for next connection")
                        }
                    }
                }
            }
        }
        if (current != "auto") TextButton(onClick = { applyRoute(service,"auto") }) { Text("Restore automatic selection") }
    }
}

@Composable
private fun ControllerReadout() {
    var enabled by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("Move a stick or press a button") }
    var device by remember { mutableIntStateOf(-1) }
    var pressed by remember { mutableStateOf(emptySet<Int>()) }
    var values by remember { mutableStateOf(emptyList<Triple<String,Float,Float>>()) }
    fun reset() {
        pressed = emptySet()
        values = emptyList()
        device = -1
        name = "Move a stick or press a button"
    }
    fun select(input: InputDevice) {
        if (device != input.id) { reset(); device = input.id; name = input.name }
    }
    OutlinedButton(onClick = { reset(); enabled = !enabled }) {
        Text(if (enabled) "Stop checking input" else "Check controller input")
    }
    if (!enabled) return
    val context = androidx.compose.ui.platform.LocalContext.current
    DisposableEffect(context) {
        val manager = context.getSystemService(android.content.Context.INPUT_SERVICE) as android.hardware.input.InputManager
        val listener = object : android.hardware.input.InputManager.InputDeviceListener {
            override fun onInputDeviceAdded(id: Int) = Unit
            override fun onInputDeviceChanged(id: Int) = Unit
            override fun onInputDeviceRemoved(id: Int) { if (device == id) reset() }
        }
        manager.registerInputDeviceListener(listener, null)
        onDispose { manager.unregisterInputDeviceListener(listener) }
    }
    Text(name, style = MaterialTheme.typography.titleMedium)
    Text(pressed.joinToString(" + ") { KeyEvent.keyCodeToString(it).removePrefix("KEYCODE_").removePrefix("BUTTON_") }
        .ifEmpty { "No buttons held" })
    AndroidView(modifier = Modifier.fillMaxWidth().height(2.dp), factory = { context ->
        object : View(context) {
            init { isFocusableInTouchMode = true }
            override fun onAttachedToWindow() { super.onAttachedToWindow(); post { requestFocus() } }
            override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
                super.onWindowFocusChanged(hasWindowFocus)
                if (!hasWindowFocus) reset()
            }
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                val input = event.device ?: return super.dispatchKeyEvent(event)
                if (event.keyCode == KeyEvent.KEYCODE_BACK || !(input.supportsSource(InputDevice.SOURCE_GAMEPAD) ||
                        input.supportsSource(InputDevice.SOURCE_JOYSTICK))) return super.dispatchKeyEvent(event)
                select(input)
                pressed = if (event.action == KeyEvent.ACTION_UP) pressed - event.keyCode else pressed + event.keyCode
                return true
            }
            override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
                val input = event.device ?: return false
                if (!event.isFromSource(InputDevice.SOURCE_JOYSTICK)) return false
                select(input)
                values = input.motionRanges.filter { (it.source and InputDevice.SOURCE_CLASS_JOYSTICK) != 0 }
                    .map { axis ->
                        val raw = event.getAxisValue(axis.axis)
                        val level = if (axis.range > 0f) (raw-axis.min)/axis.range else 0f
                        Triple(MotionEvent.axisToString(axis.axis).removePrefix("AXIS_"), raw, level)
                    }
                return true
            }
        }
    })
    values.forEach { (axis,value,level) ->
        Text("$axis   " + "%.3f".format(value), style = MaterialTheme.typography.bodySmall)
        LinearProgressIndicator(progress = { level.coerceIn(0f,1f) }, modifier = Modifier.fillMaxWidth())
    }
    TextButton(onClick = { reset() }) { Text("Clear readings") }
}
