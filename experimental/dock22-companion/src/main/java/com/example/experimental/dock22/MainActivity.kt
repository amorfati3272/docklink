package com.example.experimental.dock22

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import kotlinx.coroutines.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFFFFE46B),
                onPrimary = Color(0xFF1A1612), background = Color(0xFF111214))) {
                Surface(Modifier.fillMaxSize()) { Dock22Panel() }
            }
        }
    }
}

// Production integration can supply a review dialog for DockLink's profile editor.
@Composable
fun Dock22Panel(onReview: ((Endpoint) -> Unit)? = null) {
    val ctx = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val clipboard = LocalClipboardManager.current
    val client = remember { Dock22Client(ctx) }
    val store = remember { PcStore(ctx) }
    val scope = rememberCoroutineScope()
    var pc by remember { mutableStateOf<Pc?>(null) }
    var report by remember { mutableStateOf<Report?>(null) }
    var busy by remember { mutableStateOf(true) }
    var note by remember { mutableStateOf("Loading saved PC…") }
    var refresh by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf("") }
    val permission = "android.permission.ACCESS_LOCAL_NETWORK"
    var allowed by remember { mutableStateOf(Build.VERSION.SDK_INT < 37 ||
        ctx.checkSelfPermission(permission) == android.content.pm.PackageManager.PERMISSION_GRANTED) }
    val access = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        allowed = it
    }
    val scan = rememberLauncherForActivityResult(ScanContract()) { result ->
        val raw = result.contents
        if (raw != null) scope.launch {
            busy = true
            note = "Approve this phone in Dock22 on your PC."
            try {
                val paired = client.pair(raw)
                withContext(Dispatchers.IO) { store.save(paired) }
                pc = paired
                note = "Paired"
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { note = "Pairing failed. Scan a new Dock22 QR and approve it on the PC." }
            finally { busy = false }
        }
    }
    LaunchedEffect(Unit) {
        try {
            pc = withContext(Dispatchers.IO) { store.load() }
            note = if (pc == null) "On your computer, open Dock22 Companion and generate a QR." else "Reconnecting…"
        } catch (_: Exception) { note = "Saved pairing unavailable. Pair again." }
        finally { busy = false }
    }
    LaunchedEffect(pc,refresh,allowed,owner) {
        val target = pc ?: return@LaunchedEffect
        if (!allowed) return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var current = target
            while (isActive) {
                try {
                    val data = client.status(current)
                    if (data.pc.hosts != current.hosts || data.pc.name != current.name) {
                        withContext(Dispatchers.IO) { store.save(data.pc) }
                        current = data.pc
                    }
                    report = data
                    note = "Connected · "+data.ip
                } catch (e: CancellationException) { throw e }
                catch (e: Exception) {
                    report = null
                    note = e.message ?: "Connection failed"
                }
                delay(if (report == null) 10000 else 4000)
            }
        }
    }
    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("DOCK22  /  COMPANION", color = MaterialTheme.colorScheme.primary)
        Text(report?.pc?.name ?: pc?.name ?: "Pair a PC", style = MaterialTheme.typography.headlineMedium)
        Text(note)
        if (!allowed) Button(onClick = { access.launch(permission) }) { Text("Allow local network") }
        if (pc == null) {
            Button(enabled = !busy && allowed, onClick = {
                scan.launch(ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                    .setPrompt("Scan the QR on your own Dock22 PC").setBeepEnabled(false))
            }) { Text("Scan PC QR") }
        } else {
            Row {
                TextButton(onClick = { refresh++ }) { Text("Reconnect") }
                TextButton(onClick = {
                    pc = null
                    report = null
                    store.forget()
                    note = "Forgot PC. Revoke the phone on the PC to remove its access."
                }) { Text("Forget PC") }
            }
        }
        report?.let { data ->
            val m = data.metrics
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("CPU "+m.optString("cpuPercent","—")+"%    RAM "+m.optString("ramPercent","—")+"%")
                    Text(m.optString("freeGiB","—")+" GiB free · "+m.optString("os","PC"))
                }
            }
            Text("Shared profiles",style = MaterialTheme.typography.titleLarge)
            if (data.services.isEmpty()) Text("Select services in Dock22 before starting the companion.")
            Text("Listening is a PC-side check. Individual services use their own connections and credentials.")
            data.services.forEach { item ->
                val hostPort = item.host+":"+item.port
                val web = item.scheme in listOf("http","https")
                val value = if (web) item.scheme+"://"+hostPort else hostPort
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text(item.name+" · "+item.state,style = MaterialTheme.typography.titleMedium)
                        Text(value)
                        Row {
                            TextButton(onClick = { clipboard.setText(AnnotatedString(value)) }) { Text("Copy") }
                            if (web && item.state != "loopback only") {
                                TextButton(onClick = {
                                    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(value))) }
                                        .onFailure { error = "Browser unavailable" }
                                }) { Text("Open") }
                            }
                            if (onReview != null) TextButton(onClick = { onReview(item) }) { Text("Review") }
                        }
                    }
                }
            }
        }
        if (error.isNotEmpty()) Text(error)
    }
}
