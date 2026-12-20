package com.example.ui.screens

import android.view.InputDevice
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import com.example.ui.components.TrackpadSurface
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import com.example.ui.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import com.example.ui.icons.automirrored.filled.KeyboardReturn
import androidx.compose.material.icons.automirrored.filled.Send
import com.example.ui.icons.automirrored.filled.VolumeDown
import com.example.ui.icons.automirrored.filled.VolumeOff
import com.example.ui.icons.automirrored.filled.VolumeUp
import com.example.ui.icons.filled.Bluetooth
import com.example.ui.icons.filled.BluetoothConnected
import com.example.ui.icons.filled.BluetoothSearching
import com.example.ui.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import com.example.ui.icons.filled.ContentCopy
import com.example.ui.icons.filled.ContentPaste
import com.example.ui.icons.filled.DarkMode
import com.example.ui.icons.filled.ExpandLess
import com.example.ui.icons.filled.ExpandMore
import com.example.ui.icons.filled.Fullscreen
import com.example.ui.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Home
import com.example.ui.icons.filled.Keyboard
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import com.example.ui.icons.filled.LinkOff
import com.example.ui.icons.filled.Mouse
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import com.example.ui.icons.filled.ScreenRotation
import com.example.ui.icons.filled.SkipNext
import com.example.ui.icons.filled.SkipPrevious
import com.example.ui.icons.filled.SportsEsports
import com.example.ui.icons.filled.Stop
import com.example.ui.icons.filled.SwapHoriz
import com.example.ui.icons.filled.SwapVert
import com.example.ui.icons.filled.TouchApp
import com.example.ui.icons.filled.Tune
import com.example.ui.icons.filled.Tv
import com.example.ui.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.hid.BluetoothHidController
import com.example.core.hid.BluetoothHidState
import com.example.core.hid.DsuServerStatus
import com.example.core.hid.HidControllerProfile
import com.example.core.hid.HidKeyMap
import com.example.core.model.AdbConnectionState
import com.example.core.model.CursorMode
import com.example.core.model.DeviceProfileMatcher
import com.example.core.model.InputSubset
import com.example.core.model.MediaMacroActionType
import com.example.core.model.MediaRemoteMacro
import com.example.core.model.SavedDeviceProfile
import com.example.core.model.StreamConfig
import com.example.core.model.StreamTelemetry
import com.example.core.moonlight.MoonlightControllerSpoof
import com.example.core.moonlight.MoonlightSessionState
import com.example.core.moonlight.MoonlightVPlusConfig
import com.example.core.wear.AirMouseSensorController
import com.example.data.DockSettings
import com.example.data.GamepadGyroTarget
import com.example.data.GamepadLayoutMode
import com.example.data.GamepadStyle
import com.example.data.GamepadTouchpadVisibility
import com.example.data.VolumeKeyClickMode
import com.example.ui.components.FullScreenVirtualController
import com.example.ui.components.GamepadCustomizeDialog
import com.example.ui.components.MediaMacrosCustomizeDialog
import com.example.ui.components.RemoteKeyboardDeck
import com.example.ui.components.VirtualControllerPanel
import com.example.ui.components.rememberVirtualGamepadState
import com.example.ui.theme.MonoTextStyle
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch


@Composable
internal fun BluetoothHidConnectionCard(
    hidState: BluetoothHidState,
    savedDeviceProfiles: List<SavedDeviceProfile> = emptyList(),
    onEnableHid: () -> Unit,
    onMakeDiscoverable: () -> Unit,
    onRefreshHosts: () -> Unit,
    onConnectHost: (String) -> Unit,
    onDisconnectHost: () -> Unit
) {
    val activeHostProfile = remember(savedDeviceProfiles, hidState.connectedHostAddress, hidState.connectedHostName) {
        if (hidState.connectedHostAddress.isNullOrBlank() && hidState.connectedHostName.isNullOrBlank()) null
        else DeviceProfileMatcher.findForBluetooth(
            profiles = savedDeviceProfiles,
            macAddress = hidState.connectedHostAddress.orEmpty(),
            btName = hidState.connectedHostName.orEmpty()
        )
    }
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(
            1.dp,
            if (hidState.connectedHostName != null) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = when {
                        hidState.connectedHostName != null -> Icons.Filled.BluetoothConnected
                        hidState.isRegistered -> Icons.Filled.BluetoothSearching
                        else -> Icons.Filled.Bluetooth
                    },
                    contentDescription = null,
                    tint = if (hidState.connectedHostName != null) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = activeHostProfile?.displayName ?: hidState.connectedHostName ?: stringResource(R.string.control_bt_peripheral),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "• ${hidState.statusDetail}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onRefreshHosts,
                    modifier = Modifier.testTag("hid_refresh_hosts_btn")
                ) {
                    Icon(
                        Icons.Filled.Refresh,
                        contentDescription = "Refresh paired Bluetooth hosts",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!hidState.isRegistered) {
                    Button(
                        onClick = onEnableHid,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("hid_enable_btn")
                    ) {
                        Icon(Icons.Filled.Bluetooth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.control_enable_bt_hid),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else if (hidState.connectedHostName != null) {
                    OutlinedButton(
                        onClick = onDisconnectHost,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("hid_disconnect_btn")
                    ) {
                        Icon(Icons.Filled.LinkOff, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.action_disconnect),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                OutlinedButton(
                    onClick = onMakeDiscoverable,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("hid_discoverable_btn")
                ) {
                    Text(
                        text = stringResource(R.string.control_pair_new_host),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (hidState.bondedHosts.isNotEmpty()) {
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    hidState.bondedHosts.forEach { host ->
                        val isConnected = hidState.connectedHostAddress == host.address
                        val matchedProfile = remember(savedDeviceProfiles, host) {
                            DeviceProfileMatcher.findForBluetooth(
                                profiles = savedDeviceProfiles,
                                macAddress = host.address,
                                btName = host.name
                            )
                        }
                        val chipLabel = if (matchedProfile != null) {
                            val hidTag = matchedProfile.hidProfileId?.let { id ->
                                HidControllerProfile.fromId(id).shortLabel
                            }
                            if (hidTag != null) "${matchedProfile.displayName} • $hidTag"
                            else "${matchedProfile.displayName} • ${matchedProfile.role.shortBadge}"
                        } else {
                            host.name
                        }
                        FilterChip(
                            selected = isConnected,
                            onClick = {
                                if (isConnected) onDisconnectHost() else onConnectHost(host.address)
                            },
                            label = { Text(chipLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("hid_host_chip_${host.address}")
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun InputDeviceShareCard(
    adbState: AdbConnectionState,
    connectedEndpoint: String?,
    streamConfig: StreamConfig,
    streamTelemetry: StreamTelemetry,
    onUpdateStreamConfig: ((StreamConfig) -> StreamConfig) -> Unit,
    onStartPassthrough: () -> Unit,
    onStopPassthrough: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var scanNonce by remember { mutableIntStateOf(0) }
    var liveEventCount by remember { mutableIntStateOf(0) }
    var lastEventSource by remember { mutableStateOf<String?>(null) }
    val activityFocusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { activityFocusRequester.requestFocus() }
    }
    val attachedPeripherals = remember(scanNonce) {
        InputDevice.getDeviceIds().toList().mapNotNull { id ->
            val dev = InputDevice.getDevice(id) ?: return@mapNotNull null
            if (dev.isVirtual) return@mapNotNull null
            val sources = dev.sources
            val isGamepad = (sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
                (sources and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
            val isMouse = (sources and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE
            val isKeyboard = (sources and InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD &&
                dev.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC
            if (isGamepad || isMouse || isKeyboard) {
                val tag = when {
                    isGamepad -> "Controller"
                    isMouse -> "Mouse"
                    else -> "Keyboard"
                }
                "${dev.name} ($tag)"
            } else {
                null
            }
        }.distinct()
    }
    val serial = connectedEndpoint ?: "192.168.1.42:5555"
    val uhidCommand = remember(streamConfig, serial) { streamConfig.buildUhidShareCommand(serial) }
    val isSharingActive = streamTelemetry.isStreaming && streamTelemetry.transportLabel.startsWith("UHID Share")

    val stageAccent = if (isSharingActive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
    val stageCenterColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val stageEdgeColor = MaterialTheme.colorScheme.surfaceContainerLow
    val dotGridColor = MaterialTheme.colorScheme.outlineVariant

    Column(
        modifier = Modifier
            .fillMaxSize()
            .focusRequester(activityFocusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type == KeyEventType.KeyDown) {
                    val nativeDev = keyEvent.nativeKeyEvent.device
                    val sourceLabel = when {
                        nativeDev != null && !nativeDev.isVirtual -> nativeDev.name.take(22)
                        else -> "Key #${keyEvent.nativeKeyEvent.keyCode}"
                    }
                    liveEventCount += 1
                    lastEventSource = sourceLabel
                }
                false
            }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.changes.any { it.type == PointerType.Mouse }) {
                            liveEventCount += 1
                            lastEventSource = "Mouse"
                        }
                    }
                }
            }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 1. Pinned Top Toolbar (fixed non-scrolling rows: Input subset + Cursor mode / Rescan)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                InputSubset.entries.forEach { subset ->
                    val selected = streamConfig.inputSubset == subset
                    Surface(
                        onClick = { onUpdateStreamConfig { it.copy(inputSubset = subset) } },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("control_input_subset_${subset.id}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = subset.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = {
                        val modes = CursorMode.entries
                        val next = modes[(streamConfig.cursorMode.ordinal + 1) % modes.size]
                        onUpdateStreamConfig { it.copy(cursorMode = next) }
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("control_cursor_mode_toggle")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = streamConfig.cursorMode.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = Icons.Filled.SwapHoriz,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Surface(
                    onClick = { scanNonce += 1 },
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("refresh_attached_inputs_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.share_rescan),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 2. Center Stage Surface (matches Mouse rounded 22dp radial dot-grid stage)
        Surface(
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.5.dp, stageAccent.copy(alpha = if (isSharingActive) 0.9f else 0.55f)),
            color = stageEdgeColor,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(22.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.radialGradient(colors = listOf(stageCenterColor, stageEdgeColor)))
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val step = 36.dp.toPx()
                    val dotColor = dotGridColor.copy(alpha = 0.72f)
                    var x = step
                    while (x < size.width) {
                        var y = step
                        while (y < size.height) {
                            drawCircle(color = dotColor, radius = 1.5.dp.toPx(), center = Offset(x, y))
                            y += step
                        }
                        x += step
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Gamepad,
                        contentDescription = null,
                        tint = stageAccent.copy(alpha = 0.8f),
                        modifier = Modifier.size(34.dp)
                    )
                    Text(
                        text = stringResource(R.string.share_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = stageAccent,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = stringResource(R.string.share_subtitle),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    // Live Peripheral Activity Monitor Card
                    Surface(
                        color = if (isSharingActive) {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isSharingActive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("share_live_activity_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isSharingActive) MaterialTheme.colorScheme.secondary
                                                else MaterialTheme.colorScheme.outline
                                            )
                                    )
                                    Text(
                                        text = stringResource(
                                            if (isSharingActive) R.string.share_activity_live else R.string.share_activity_standby
                                        ),
                                        style = MonoTextStyle,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSharingActive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "${attachedPeripherals.size} USB/BT",
                                    style = MonoTextStyle,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            val eventSourceSnapshot = lastEventSource
                            Text(
                                text = if (liveEventCount > 0 && eventSourceSnapshot != null) {
                                    stringResource(R.string.share_activity_last_event, eventSourceSnapshot, liveEventCount)
                                } else {
                                    stringResource(R.string.share_activity_waiting)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (liveEventCount > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.share_attached_header, attachedPeripherals.size),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (attachedPeripherals.isNotEmpty()) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary
                            )
                            if (attachedPeripherals.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.share_no_devices),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                attachedPeripherals.forEach { label ->
                                    Text(
                                        text = "• $label",
                                        style = MonoTextStyle,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = uhidCommand,
                                style = MonoTextStyle,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { clipboard.setText(AnnotatedString(uhidCommand)) },
                                modifier = Modifier.testTag("copy_uhid_command_btn")
                            ) {
                                Icon(
                                    Icons.Filled.ContentCopy,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Pinned Bottom Primary CTA (matches Mouse bottom action bar)
        Button(
            onClick = { if (isSharingActive) onStopPassthrough() else onStartPassthrough() },
            enabled = isSharingActive || adbState == AdbConnectionState.CONNECTED,
            shape = RoundedCornerShape(26.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isSharingActive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                contentColor = if (isSharingActive) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onSecondary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .testTag("toggle_input_passthrough_btn")
        ) {
            Icon(
                imageVector = if (isSharingActive) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = when {
                    isSharingActive -> stringResource(R.string.share_stop)
                    adbState == AdbConnectionState.CONNECTED -> stringResource(
                        R.string.share_start_target,
                        connectedEndpoint ?: ""
                    )
                    else -> stringResource(R.string.share_connect_adb_first)
                },
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

