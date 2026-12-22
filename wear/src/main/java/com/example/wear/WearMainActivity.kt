package com.example.wear

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.hid.BluetoothHidController
import com.example.core.link.DeviceLinkState
import com.example.core.link.VolumeStreamType
import com.example.core.wear.AirMouseSensorController
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.roundToInt

private enum class WearPane {
    REMOTE,
    TRACKPAD
}

/**
 * Dedicated standalone Wear OS activity.
 * Supports:
 * - Android 12+ Bluetooth HID runtime permissions (`BLUETOOTH_CONNECT` / `BLUETOOTH_ADVERTISE`)
 * - 1-tap Bluetooth HID host connection & disconnect
 * - Dual-path Trackpad & Air Mouse routing: Bluetooth HID primary with automatic Phone Link RPC fallback
 * - Phone media, volume, and Find Phone remote controls over Wear Data Layer / Link transports.
 */
class WearMainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val wearApp = application as DockLinkWearApplication
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFF00E5FF),
                    secondary = Color(0xFF39FF14),
                    background = Color(0xFF000000),
                    surface = Color(0xFF12161C),
                    onPrimary = Color(0xFF00141A),
                    onBackground = Color(0xFFF2F6FA),
                    onSurface = Color(0xFFF2F6FA)
                )
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    WearStandaloneConsole(wearApp = wearApp)
                }
            }
        }
    }
}

@Composable
private fun WearStandaloneConsole(wearApp: DockLinkWearApplication) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val hidState by wearApp.bluetoothHid.state.collectAsStateWithLifecycle()
    val transportState by wearApp.linkTransportRouter.state.collectAsStateWithLifecycle()

    var activePane by remember { mutableStateOf(WearPane.REMOTE) }
    var linkState by remember { mutableStateOf(DeviceLinkState()) }
    var airMouseEnabled by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf("Syncing with paired phone…") }

    fun checkBtPermissions(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_ADVERTISE) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    var hasBtPermissions by remember { mutableStateOf(checkBtPermissions()) }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (results[Manifest.permission.BLUETOOTH_CONNECT] == true ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED) &&
                (results[Manifest.permission.BLUETOOTH_ADVERTISE] == true ||
                    ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_ADVERTISE) == PackageManager.PERMISSION_GRANTED)
        } else {
            true
        }
        hasBtPermissions = granted
        if (granted) {
            wearApp.bluetoothHid.refreshBondedHosts()
            wearApp.bluetoothHid.registerHidProfile()
            statusMessage = "Bluetooth HID ready"
        } else {
            statusMessage = "Bluetooth permission denied"
        }
    }

    fun requestBluetoothHidPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            btPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.BLUETOOTH_ADVERTISE
                )
            )
        } else {
            hasBtPermissions = true
            wearApp.bluetoothHid.refreshBondedHosts()
            wearApp.bluetoothHid.registerHidProfile()
        }
    }

    // Coalesced Phone Link pointer accumulator so Trackpad & Air Mouse feel smooth without flooding Wear RPC
    val pendingLinkDx = remember { AtomicInteger(0) }
    val pendingLinkDy = remember { AtomicInteger(0) }

    LaunchedEffect(Unit) {
        while (true) {
            val dx = pendingLinkDx.getAndSet(0)
            val dy = pendingLinkDy.getAndSet(0)
            if ((dx != 0 || dy != 0) &&
                !wearApp.bluetoothHid.isConnected() &&
                wearApp.linkTransportRouter.isAnyLinkConnected()
            ) {
                wearApp.linkTransportRouter.sendRpc(
                    op = "wear_pointer_delta",
                    args = JSONObject()
                        .put("dx", dx)
                        .put("dy", dy)
                        .put("wheel", 0),
                    timeoutMs = 2_000L
                )
            }
            delay(36L)
        }
    }

    fun dispatchPointerDelta(dx: Int, dy: Int) {
        if (dx == 0 && dy == 0) return
        if (wearApp.bluetoothHid.isConnected()) {
            wearApp.bluetoothHid.sendMouseReport(dx, dy)
        } else if (wearApp.linkTransportRouter.isAnyLinkConnected()) {
            pendingLinkDx.addAndGet(dx)
            pendingLinkDy.addAndGet(dy)
        }
    }

    fun dispatchMouseClick(buttonBit: Int) {
        if (wearApp.bluetoothHid.isConnected()) {
            wearApp.bluetoothHid.sendMouseClick(buttonBit)
        } else if (wearApp.linkTransportRouter.isAnyLinkConnected()) {
            val buttonName = if (buttonBit == BluetoothHidController.MOUSE_RIGHT) "right" else "left"
            scope.launch {
                wearApp.linkTransportRouter.sendRpc(
                    op = "wear_mouse_click",
                    args = JSONObject().put("button", buttonName),
                    timeoutMs = 2_000L
                )
            }
        } else {
            statusMessage = if (!hasBtPermissions) "Grant Bluetooth or link phone" else "Connect BT HID or Phone Link"
        }
    }

    suspend fun refreshPhoneState() {
        val powerRes = wearApp.deviceLinkController.fetchPowerSystemState(linkState.powerSystem)
        val soundRes = wearApp.deviceLinkController.fetchSoundMediaState(linkState.soundMedia)
        linkState = linkState.copy(
            powerSystem = powerRes.getOrElse { linkState.powerSystem },
            soundMedia = soundRes.getOrElse { linkState.soundMedia }
        )
        statusMessage = if (powerRes.isSuccess || soundRes.isSuccess) {
            "Synced with phone"
        } else {
            transportState.connectedPeer?.name?.let { "Linked: $it" } ?: "Wear Data Layer standby"
        }
    }

    val airMouse = remember {
        AirMouseSensorController(
            context = wearApp.applicationContext,
            onPointerDelta = { dx, dy ->
                dispatchPointerDelta(dx, dy)
            },
            onDoublePinchClick = {
                dispatchMouseClick(BluetoothHidController.MOUSE_LEFT)
            }
        )
    }

    DisposableEffect(Unit) {
        wearApp.bluetoothHid.startMonitoring()
        if (hasBtPermissions) {
            wearApp.bluetoothHid.refreshBondedHosts()
        }
        onDispose {
            airMouse.stop()
            wearApp.bluetoothHid.stopMonitoring()
        }
    }

    DisposableEffect(airMouseEnabled) {
        airMouse.airMouseEnabled = airMouseEnabled
        if (airMouseEnabled) airMouse.start() else airMouse.stop()
        onDispose { airMouse.stop() }
    }

    LaunchedEffect(Unit) {
        wearApp.linkTransportRouter.setHostServerEnabled(true)
        refreshPhoneState()
    }

    val phoneBattery = linkState.powerSystem.batteryPercent
    val musicVol = linkState.soundMedia.volumes[VolumeStreamType.MEDIA]
    val hidConnected = hidState.connectedHostAddress != null
    val phoneLinked = transportState.connectedPeer != null || wearApp.linkTransportRouter.isAnyLinkConnected()
    val pointerRouteLabel = when {
        hidConnected -> "BT HID · ${hidState.connectedHostName ?: "Host"}"
        phoneLinked -> "Phone Link Relay"
        !hasBtPermissions -> "Grant Bluetooth Permission"
        hidState.isRegistered -> "BT HID Standby"
        else -> "No Host Connected"
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("wear_standalone_root"),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Text(
                text = "DOCKLINK WEAR",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = buildString {
                    if (phoneBattery >= 0) append("Phone $phoneBattery% · ")
                    append(if (hidConnected) "BT HID Live" else statusMessage)
                },
                fontSize = 10.sp,
                color = Color(0xFF9BA8B8),
                textAlign = TextAlign.Center
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = { activePane = WearPane.REMOTE },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (activePane == WearPane.REMOTE) MaterialTheme.colorScheme.primary else Color(0xFF1A2029)
                    ),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("wear_tab_remote")
                ) {
                    Text("Remote", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = { activePane = WearPane.TRACKPAD },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (activePane == WearPane.TRACKPAD) MaterialTheme.colorScheme.primary else Color(0xFF1A2029)
                    ),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("wear_tab_pad")
                ) {
                    Text("Pad", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (activePane == WearPane.REMOTE) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            scope.launch { wearApp.deviceLinkController.sendMediaAction("previous") }
                        },
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("wear_media_prev")
                    ) {
                        Text("Prev", fontSize = 11.sp)
                    }
                    Button(
                        onClick = {
                            scope.launch { wearApp.deviceLinkController.sendMediaAction("play_pause") }
                        },
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("wear_media_play")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = "Play or pause", modifier = Modifier.size(18.dp))
                    }
                    OutlinedButton(
                        onClick = {
                            scope.launch { wearApp.deviceLinkController.sendMediaAction("next") }
                        },
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("wear_media_next")
                    ) {
                        Text("Next", fontSize = 11.sp)
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val max = (musicVol?.max ?: 15).coerceAtLeast(1)
                                val next = ((musicVol?.current ?: 7) - 1).coerceAtLeast(0)
                                wearApp.deviceLinkController.setVolume(VolumeStreamType.MEDIA, next, max)
                                refreshPhoneState()
                            }
                        },
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("wear_vol_down")
                    ) {
                        Text("Vol −", fontSize = 11.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val max = (musicVol?.max ?: 15).coerceAtLeast(1)
                                val next = ((musicVol?.current ?: 7) + 1).coerceAtMost(max)
                                wearApp.deviceLinkController.setVolume(VolumeStreamType.MEDIA, next, max)
                                refreshPhoneState()
                            }
                        },
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("wear_vol_up")
                    ) {
                        Text("Vol +", fontSize = 11.sp)
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val maxNotif = linkState.soundMedia.volumes[VolumeStreamType.NOTIFICATION]?.max ?: 7
                                val maxMusic = musicVol?.max ?: 15
                                wearApp.deviceLinkController.triggerFindDevicePulse(maxNotif, maxMusic)
                                statusMessage = "Ringing phone…"
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("wear_find_phone")
                    ) {
                        Text("Ring Phone", fontSize = 11.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            scope.launch { refreshPhoneState() }
                        },
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.size(48.dp).testTag("wear_refresh_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Sync phone state", modifier = Modifier.size(16.dp))
                    }
                }
            }
        } else {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (hidConnected || phoneLinked) Color(0xFF0E2A33) else Color(0xFF211A1A),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = pointerRouteLabel,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (hidConnected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(106.dp)
                        .background(Color(0xFF141A22), RoundedCornerShape(18.dp))
                        .pointerInput(hidConnected, phoneLinked) {
                            detectTapGestures(
                                onTap = {
                                    dispatchMouseClick(BluetoothHidController.MOUSE_LEFT)
                                },
                                onDoubleTap = {
                                    dispatchMouseClick(BluetoothHidController.MOUSE_RIGHT)
                                }
                            )
                        }
                        .pointerInput(hidConnected, phoneLinked) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                dispatchPointerDelta(
                                    dx = (dragAmount.x * 1.6f).roundToInt(),
                                    dy = (dragAmount.y * 1.6f).roundToInt()
                                )
                            }
                        }
                        .testTag("wear_touchpad_surface"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Slide to move\nTap = Left · 2x = Right",
                        fontSize = 10.sp,
                        color = Color(0xFF8EA0B5),
                        textAlign = TextAlign.Center
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Button(
                        onClick = { airMouseEnabled = !airMouseEnabled },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (airMouseEnabled) MaterialTheme.colorScheme.secondary else Color(0xFF1E2631)
                        ),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("wear_airmouse_toggle")
                    ) {
                        Text(if (airMouseEnabled) "Air ON" else "Air Mouse", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            when {
                                !hasBtPermissions -> requestBluetoothHidPermissions()
                                hidConnected -> wearApp.bluetoothHid.disconnectHost()
                                else -> {
                                    wearApp.bluetoothHid.refreshBondedHosts()
                                    wearApp.bluetoothHid.registerHidProfile()
                                    wearApp.bluetoothHid.autoReconnectLastHostIfIdle()
                                }
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("wear_hid_enable")
                    ) {
                        Text(
                            text = when {
                                !hasBtPermissions -> "Grant BT"
                                hidConnected -> "Unlink"
                                hidState.isRegistered -> "Reconnect"
                                else -> "BT HID"
                            },
                            fontSize = 10.sp
                        )
                    }
                }
            }

            if (hasBtPermissions && !hidConnected && hidState.bondedHosts.isNotEmpty()) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Paired BT Hosts",
                            fontSize = 10.sp,
                            color = Color(0xFF8EA0B5),
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        )
                        hidState.bondedHosts.take(4).forEach { host ->
                            OutlinedButton(
                                onClick = {
                                    if (!hidState.isRegistered) {
                                        wearApp.bluetoothHid.registerHidProfile()
                                    }
                                    wearApp.bluetoothHid.connectHost(host.address)
                                    statusMessage = "Connecting ${host.name}…"
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("wear_bt_host_${host.address}")
                            ) {
                                Text(
                                    text = host.name.ifBlank { host.address },
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(14.dp)) }
    }
}
