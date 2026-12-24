package com.example.ui.screens

import android.content.Context
import android.hardware.input.InputManager
import android.os.Build
import android.view.InputDevice
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.model.AdbConnectionState
import com.example.core.model.StreamConfig
import com.example.core.model.StreamTelemetry
import com.example.ui.icons.filled.Bluetooth
import com.example.ui.icons.filled.DesktopWindows
import com.example.ui.icons.filled.Devices
import com.example.ui.icons.filled.Keyboard
import com.example.ui.icons.filled.Mouse
import com.example.ui.icons.filled.SportsEsports
import com.example.ui.icons.filled.Touchpad
import com.example.ui.icons.filled.Usb
import com.example.ui.theme.MonoTextStyle

private enum class ConnectedInputKind(val label: String) {
    GAMEPAD("Gamepad"),
    KEYBOARD("Keyboard"),
    MOUSE("Mouse / Pointer"),
    TOUCHPAD("Touchpad"),
    STYLUS("Stylus"),
    OTHER("Peripheral")
}

private data class ConnectedInputInfo(
    val id: Int,
    val name: String,
    val kind: ConnectedInputKind,
    val isExternal: Boolean,
    val isGamepad: Boolean,
    val sourceSummary: String,
    val vendorProduct: String
)

private fun queryConnectedInputDevices(context: Context): List<ConnectedInputInfo> {
    val inputManager = context.getSystemService(Context.INPUT_SERVICE) as? InputManager ?: return emptyList()
    return inputManager.inputDeviceIds
        .toList()
        .mapNotNull { id -> inputManager.getInputDevice(id) }
        .filter { dev ->
            if (dev.isVirtual) return@filter false
            val external = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                dev.isExternal
            } else {
                !dev.name.contains("gpio", ignoreCase = true) &&
                    !dev.name.contains("touchscreen", ignoreCase = true) &&
                    !dev.name.contains("sec_touch", ignoreCase = true) &&
                    !dev.name.contains("pwr", ignoreCase = true)
            }
            val src = dev.sources
            val isPad = ((src and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD) ||
                ((src and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK)
            val isMouse = (src and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE
            val isTouchpad = (src and InputDevice.SOURCE_TOUCHPAD) == InputDevice.SOURCE_TOUCHPAD
            val isStylus = (src and InputDevice.SOURCE_STYLUS) == InputDevice.SOURCE_STYLUS
            val isAlphaKb = dev.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC
            external || isPad || isMouse || isTouchpad || isAlphaKb || (external && isStylus)
        }
        .map { dev ->
            val src = dev.sources
            val isPad = ((src and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD) ||
                ((src and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK)
            val isMouse = (src and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE
            val isTouchpad = (src and InputDevice.SOURCE_TOUCHPAD) == InputDevice.SOURCE_TOUCHPAD
            val isStylus = (src and InputDevice.SOURCE_STYLUS) == InputDevice.SOURCE_STYLUS
            val isAlphaKb = dev.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC

            val kind = when {
                isPad -> ConnectedInputKind.GAMEPAD
                isAlphaKb -> ConnectedInputKind.KEYBOARD
                isTouchpad -> ConnectedInputKind.TOUCHPAD
                isMouse -> ConnectedInputKind.MOUSE
                isStylus -> ConnectedInputKind.STYLUS
                else -> ConnectedInputKind.OTHER
            }
            val capabilities = buildList {
                if (isPad) add("Gamepad")
                if (isAlphaKb) add("Keyboard")
                if (isMouse) add("Mouse")
                if (isTouchpad) add("Touchpad")
                if (isStylus) add("Stylus")
            }.ifEmpty { listOf("HID") }.joinToString(" • ")

            val external = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) dev.isExternal else true
            val vp = if (dev.vendorId != 0 || dev.productId != 0) {
                "VID %04X : PID %04X".format(dev.vendorId, dev.productId)
            } else {
                "ID #${dev.id}"
            }

            ConnectedInputInfo(
                id = dev.id,
                name = dev.name.ifBlank { "Input Device #${dev.id}" },
                kind = kind,
                isExternal = external,
                isGamepad = isPad,
                sourceSummary = capabilities,
                vendorProduct = vp
            )
        }
        .sortedWith(compareByDescending<ConnectedInputInfo> { it.isGamepad }.thenBy { it.kind.ordinal }.thenBy { it.name })
}

private fun ConnectedInputKind.icon(): ImageVector = when (this) {
    ConnectedInputKind.GAMEPAD -> Icons.Filled.SportsEsports
    ConnectedInputKind.KEYBOARD -> Icons.Filled.Keyboard
    ConnectedInputKind.MOUSE -> Icons.Filled.Mouse
    ConnectedInputKind.TOUCHPAD -> Icons.Filled.Touchpad
    ConnectedInputKind.STYLUS -> Icons.Filled.Touchpad
    ConnectedInputKind.OTHER -> Icons.Filled.Usb
}

private fun ShareInputTarget.icon(): ImageVector = when (this) {
    ShareInputTarget.ADB_UHID -> Icons.Filled.Usb
    ShareInputTarget.BLUETOOTH_HID -> Icons.Filled.Bluetooth
    ShareInputTarget.MOONLIGHT -> Icons.Filled.DesktopWindows
}

/**
 * Dedicated screen for forwarding physical USB/Bluetooth peripherals attached to the phone.
 * Shows every currently connected external input device and a live routing map of where its input goes.
 */
@Composable
internal fun ShareInputScreen(
    availableShareTargets: List<ShareInputTarget>,
    shareTarget: ShareInputTarget,
    onSelectShareTarget: (ShareInputTarget) -> Unit,
    targetEndpointLabel: String?,
    targetConnected: Boolean,
    uhidShareActive: Boolean,
    padDevices: List<Pair<Int, String>>,
    sharedPadId: Int?,
    onToggleSharedPad: (Int) -> Unit,
    adbState: AdbConnectionState,
    connectedEndpoint: String?,
    streamConfig: StreamConfig,
    streamTelemetry: StreamTelemetry,
    onUpdateStreamConfig: ((StreamConfig) -> StreamConfig) -> Unit,
    onStartInputPassthrough: () -> Unit,
    onStopInputPassthrough: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var refreshNonce by remember { mutableIntStateOf(0) }

    DisposableEffect(context) {
        val inputManager = context.getSystemService(Context.INPUT_SERVICE) as? InputManager
        val listener = object : InputManager.InputDeviceListener {
            override fun onInputDeviceAdded(deviceId: Int) { refreshNonce++ }
            override fun onInputDeviceRemoved(deviceId: Int) { refreshNonce++ }
            override fun onInputDeviceChanged(deviceId: Int) { refreshNonce++ }
        }
        inputManager?.registerInputDeviceListener(listener, null)
        onDispose { inputManager?.unregisterInputDeviceListener(listener) }
    }

    val connectedDevices = remember(context, refreshNonce) {
        queryConnectedInputDevices(context)
    }

    val activeTargetName = targetEndpointLabel?.takeIf { it.isNotBlank() } ?: when (shareTarget) {
        ShareInputTarget.ADB_UHID -> connectedEndpoint?.takeIf { it.isNotBlank() } ?: "ADB Target (not connected)"
        ShareInputTarget.BLUETOOTH_HID -> "Bluetooth HID Host (not connected)"
        ShareInputTarget.MOONLIGHT -> "Moonlight PC (not connected)"
    }

    val destinationProtocol = when (shareTarget) {
        ShareInputTarget.ADB_UHID -> "USB/ADB UHID Tunnel"
        ShareInputTarget.BLUETOOTH_HID -> "Bluetooth HID Report"
        ShareInputTarget.MOONLIGHT -> "Moonlight ENet Gamepad"
    }

    val liveRoutesCount = connectedDevices.count { dev ->
        when {
            dev.isGamepad && sharedPadId == dev.id && targetConnected -> true
            shareTarget == ShareInputTarget.ADB_UHID && uhidShareActive &&
                (dev.kind == ConnectedInputKind.KEYBOARD || dev.kind == ConnectedInputKind.MOUSE || dev.kind == ConnectedInputKind.TOUCHPAD) -> true
            else -> false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .testTag("share_input_screen")
    ) {
        // Top Header Bar
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .align(Alignment.CenterHorizontally)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("share_input_back_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to Virtual Controls"
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Share Input",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${connectedDevices.size} connected • $liveRoutesCount routing live",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (liveRoutesCount > 0) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = { refreshNonce++ },
                    modifier = Modifier.testTag("share_input_refresh_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Refresh connected input devices"
                    )
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.CenterHorizontally),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Live Output Destination Card
            item(key = "destination") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(
                        1.dp,
                        if (targetConnected) MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)
                        else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Devices,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Destination Target",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (targetConnected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (targetConnected) MaterialTheme.colorScheme.secondary
                                                else MaterialTheme.colorScheme.outline
                                            )
                                    )
                                    Text(
                                        text = if (targetConnected) "READY" else "OFFLINE",
                                        style = MonoTextStyle,
                                        fontWeight = FontWeight.Bold,
                                        color = if (targetConnected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            availableShareTargets.forEach { target ->
                                FilterChip(
                                    selected = shareTarget == target,
                                    onClick = { onSelectShareTarget(target) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = target.icon(),
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = target.label,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("share_screen_target_${target.shortCode.lowercase()}")
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = shareTarget.icon(),
                                    contentDescription = null,
                                    tint = if (targetConnected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = activeTargetName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = destinationProtocol,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Real ADB UHID Passthrough controls when ADB UHID is chosen
            if (shareTarget == ShareInputTarget.ADB_UHID) {
                item(key = "uhid_card") {
                    InputDeviceShareCard(
                        adbState = adbState,
                        connectedEndpoint = connectedEndpoint,
                        streamConfig = streamConfig,
                        streamTelemetry = streamTelemetry,
                        onUpdateStreamConfig = onUpdateStreamConfig,
                        onStartPassthrough = onStartInputPassthrough,
                        onStopPassthrough = onStopInputPassthrough,
                        compactDrawer = false
                    )
                }
            }

            // 3. Connected Hardware Devices & Live Routing Map
            item(key = "devices_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Connected to This Phone",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${connectedDevices.size} found",
                        style = MonoTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (connectedDevices.isEmpty()) {
                item(key = "empty_devices") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("share_input_empty_state")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Usb,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = "No external input devices connected",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Plug in a USB controller, keyboard, or mouse (or pair a Bluetooth peripheral) to see it here and route it to $activeTargetName.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(connectedDevices, key = { it.id }) { device ->
                    val matchesShareablePad = padDevices.any { it.first == device.id }
                    val isPadShared = matchesShareablePad && sharedPadId == device.id && targetConnected
                    val isUhidForwarded = shareTarget == ShareInputTarget.ADB_UHID && uhidShareActive &&
                        (device.kind == ConnectedInputKind.KEYBOARD ||
                            device.kind == ConnectedInputKind.MOUSE ||
                            device.kind == ConnectedInputKind.TOUCHPAD)
                    val isRoutingLive = isPadShared || isUhidForwarded
                    val routeSupported = when {
                        device.isGamepad -> true
                        shareTarget == ShareInputTarget.ADB_UHID -> true
                        else -> false
                    }
                    val routeDestinationText = when {
                        isPadShared -> activeTargetName
                        isUhidForwarded -> "$activeTargetName (UHID)"
                        device.isGamepad -> activeTargetName
                        shareTarget == ShareInputTarget.ADB_UHID -> "$activeTargetName (via UHID)"
                        shareTarget == ShareInputTarget.BLUETOOTH_HID -> "Needs ADB UHID for KB/Mouse"
                        else -> "Gamepad only on Moonlight"
                    }

                    ConnectedDeviceRouteCard(
                        device = device,
                        destinationText = routeDestinationText,
                        destinationIcon = shareTarget.icon(),
                        isRoutingLive = isRoutingLive,
                        routeSupported = routeSupported,
                        targetConnected = targetConnected,
                        canToggleGamepadShare = matchesShareablePad,
                        isPadShared = sharedPadId == device.id,
                        onToggleGamepadShare = { onToggleSharedPad(device.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ConnectedDeviceRouteCard(
    device: ConnectedInputInfo,
    destinationText: String,
    destinationIcon: ImageVector,
    isRoutingLive: Boolean,
    routeSupported: Boolean,
    targetConnected: Boolean,
    canToggleGamepadShare: Boolean,
    isPadShared: Boolean,
    onToggleGamepadShare: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isRoutingLive) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.38f)
        else MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = if (isRoutingLive) 1.5.dp else 1.dp,
            color = if (isRoutingLive) MaterialTheme.colorScheme.secondary
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("connected_input_card_${device.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isRoutingLive) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = device.kind.icon(),
                            contentDescription = device.kind.label,
                            tint = if (isRoutingLive) MaterialTheme.colorScheme.onSecondaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = device.name,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${device.sourceSummary} • ${device.vendorProduct}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = when {
                        isRoutingLive -> MaterialTheme.colorScheme.secondaryContainer
                        !routeSupported -> MaterialTheme.colorScheme.surfaceContainerHighest
                        targetConnected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        else -> MaterialTheme.colorScheme.surfaceContainerHighest
                    }
                ) {
                    Text(
                        text = when {
                            isRoutingLive -> stringResource(R.string.label_live_upper)
                            !routeSupported -> "INFO"
                            targetConnected -> "READY"
                            else -> "WAIT"
                        },
                        style = MonoTextStyle,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            isRoutingLive -> MaterialTheme.colorScheme.onSecondaryContainer
                            !routeSupported -> MaterialTheme.colorScheme.onSurfaceVariant
                            targetConnected -> MaterialTheme.colorScheme.onPrimaryContainer
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Visual pipeline showing where this device's input goes
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = device.kind.label,
                        style = MonoTextStyle,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "routes to",
                        tint = if (isRoutingLive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Icon(
                        imageVector = destinationIcon,
                        contentDescription = null,
                        tint = if (isRoutingLive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = destinationText,
                        style = MonoTextStyle,
                        fontWeight = if (isRoutingLive) FontWeight.Bold else FontWeight.Normal,
                        color = if (isRoutingLive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (canToggleGamepadShare) {
                if (isPadShared) {
                    OutlinedButton(
                        onClick = onToggleGamepadShare,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("share_pad_screen_${device.id}")
                    ) {
                        Text("Stop Sharing Controller")
                    }
                } else {
                    Button(
                        onClick = onToggleGamepadShare,
                        enabled = targetConnected,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("share_pad_screen_${device.id}")
                    ) {
                        Text(
                            if (targetConnected) "Route to Destination"
                            else "Connect Destination to Share"
                        )
                    }
                }
            } else if (device.isGamepad) {
                Spacer(Modifier.width(0.dp))
                Text(
                    text = "Detected as controller. Reconnect or use ADB UHID passthrough to forward.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
