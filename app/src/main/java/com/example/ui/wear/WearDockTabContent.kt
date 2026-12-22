package com.example.ui.wear

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.hid.BluetoothHidController
import com.example.core.hid.HidKeyMap
import com.example.core.wear.PinchGestureMode
import com.example.core.wear.SensorTelemetrySample
import com.example.ui.components.WearSensorMiniLab
import com.example.ui.icons.automirrored.filled.NavigateBefore
import com.example.ui.icons.automirrored.filled.NavigateNext
import com.example.ui.icons.automirrored.filled.VolumeDown
import com.example.ui.icons.automirrored.filled.VolumeOff
import com.example.ui.icons.automirrored.filled.VolumeUp
import com.example.ui.icons.filled.Dashboard
import com.example.ui.icons.filled.Link
import com.example.ui.icons.filled.Mouse
import com.example.ui.icons.filled.MyLocation
import com.example.ui.icons.filled.PanToolAlt
import com.example.ui.icons.filled.ScreenRotation
import com.example.ui.icons.filled.Sensors
import com.example.ui.icons.filled.SkipNext
import com.example.ui.icons.filled.SkipPrevious
import com.example.ui.icons.filled.Slideshow
import com.example.ui.icons.filled.Speed
import com.example.ui.icons.filled.TouchApp
import com.example.ui.icons.filled.ViewCarousel
import com.example.ui.theme.MeshEmerald
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.TelemetryAmber

internal enum class WearTab(val label: String, val icon: ImageVector) {
    DOCK("Dock", Icons.Filled.Dashboard),
    LINK("Link", Icons.Filled.Link),
    SETTINGS("Settings", Icons.Filled.Settings)
}

@Composable
internal fun WearDockTabContent(
    mouseSurface: WearMouseSurface,
    onSelectMouseSurface: (WearMouseSurface) -> Unit,
    bodyMaxWidth: Dp,
    bodyGap: Dp,
    pickerTileHeight: Dp,
    primaryCircleSize: Dp,
    isTightWatch: Boolean,
    isHidConnected: Boolean,
    listState: LazyListState,
    airMouseActive: Boolean,
    onSetAirMouseActive: (Boolean) -> Unit,
    airMouseSpeedLevel: Int,
    onCycleAirMouseSpeed: () -> Unit,
    pinchClickEnabled: Boolean,
    onTogglePinchOrReleaseHold: () -> Unit,
    pinchMode: PinchGestureMode,
    onSelectPinchMode: (PinchGestureMode) -> Unit,
    pinchClickCount: Int,
    isPinchHeld: Boolean,
    impulseLevelProvider: () -> Float,
    showRawSensors: Boolean,
    onToggleRawSensors: () -> Unit,
    sensorSamples: List<SensorTelemetrySample>,
    latestSample: SensorTelemetrySample,
    peakAccel: Float,
    thresholdMs2: Float,
    onStepThreshold: (Float) -> Unit,
    onResetPeak: () -> Unit,
    haptics: HapticFeedback,
    onFeedback: (String?) -> Unit,
    onSendKey: (keyCode: Int, label: String, hidConsumerUsage: Int?) -> Unit,
    onHidKeyTap: (Byte, Byte) -> Unit,
    onDispatchPointerMove: (dx: Int, dy: Int, wheel: Int) -> Unit,
    onDispatchMouseClick: (buttonBit: Int, sourceLabel: String) -> Unit,
    onRecenterAirMouse: () -> Unit
) {
    when (mouseSurface) {
        WearMouseSurface.PICKER -> {
            Column(
                modifier = Modifier.widthIn(max = bodyMaxWidth),
                verticalArrangement = Arrangement.spacedBy(bodyGap, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(bodyGap)
                ) {
                    WearCompactModeTile(
                        title = "Touchpad",
                        icon = Icons.Filled.TouchApp,
                        accentColor = SignalCyan,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSetAirMouseActive(false)
                            onSelectMouseSurface(WearMouseSurface.TOUCHPAD)
                            onFeedback(null)
                        },
                        testTag = "wear_select_touchpad",
                        modifier = Modifier.weight(1f).heightIn(min = pickerTileHeight)
                    )
                    WearCompactModeTile(
                        title = "Air Mouse",
                        icon = Icons.Filled.ScreenRotation,
                        accentColor = MeshEmerald,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSetAirMouseActive(true)
                            onSelectMouseSurface(WearMouseSurface.AIR_MOUSE)
                            onFeedback("Tilt wrist to aim")
                        },
                        testTag = "wear_select_air_mouse",
                        modifier = Modifier.weight(1f).heightIn(min = pickerTileHeight)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(bodyGap)
                ) {
                    WearCompactModeTile(
                        title = "Media",
                        icon = Icons.Filled.PlayArrow,
                        accentColor = TelemetryAmber,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSetAirMouseActive(false)
                            onSelectMouseSurface(WearMouseSurface.MEDIA)
                            onFeedback(null)
                        },
                        testTag = "wear_select_media",
                        modifier = Modifier.weight(1f).heightIn(min = pickerTileHeight)
                    )
                    WearCompactModeTile(
                        title = "Slides",
                        icon = Icons.Filled.Slideshow,
                        accentColor = Color(0xFFF8A8BC),
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSetAirMouseActive(false)
                            onSelectMouseSurface(WearMouseSurface.SLIDES)
                            onFeedback(null)
                        },
                        testTag = "wear_select_slides",
                        modifier = Modifier.weight(1f).heightIn(min = pickerTileHeight)
                    )
                }
            }
        }

        WearMouseSurface.SLIDES -> {
            val slidesAccent = Color(0xFFF8A8BC)
            fun sendSlideKey(hidUsage: Byte, androidKeyCode: Int, label: String) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                if (isHidConnected) {
                    onHidKeyTap(hidUsage, 0)
                    onFeedback("$label (BT HID)")
                } else {
                    onSendKey(androidKeyCode, label, null)
                }
            }
            Column(
                modifier = Modifier.widthIn(max = bodyMaxWidth),
                verticalArrangement = Arrangement.spacedBy(bodyGap, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = Color(0xFF17181C),
                    border = BorderStroke(1.dp, slidesAccent.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wear_slides_nav_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = if (isTightWatch) 0.dp else 4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        WearCircleKeyButton(
                            icon = Icons.AutoMirrored.Filled.NavigateBefore,
                            label = "Previous slide",
                            onClick = { sendSlideKey(HidKeyMap.KEY_LEFT, 21, "Prev Slide") },
                            testTag = "wear_slides_prev"
                        )
                        Surface(
                            onClick = { sendSlideKey(HidKeyMap.KEY_RIGHT, 22, "Next Slide") },
                            shape = CircleShape,
                            color = slidesAccent,
                            modifier = Modifier
                                .size(primaryCircleSize)
                                .testTag("wear_slides_next")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.NavigateNext,
                                    contentDescription = "Next slide",
                                    tint = ObsidianBg,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        onClick = { sendSlideKey(HidKeyMap.KEY_F5, 135, "Start Show") },
                        shape = RoundedCornerShape(99.dp),
                        color = Color(0xFF1C1E23),
                        border = BorderStroke(1.dp, MeshEmerald.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("wear_slides_start")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("F5", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MeshEmerald)
                        }
                    }
                    Surface(
                        onClick = { sendSlideKey(HidKeyMap.KEY_ESC, 111, "Exit Show") },
                        shape = RoundedCornerShape(99.dp),
                        color = Color(0xFF1C1E23),
                        border = BorderStroke(1.dp, com.example.ui.theme.AlertCoral.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("wear_slides_esc")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("Esc", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = com.example.ui.theme.AlertCoral)
                        }
                    }
                    Surface(
                        onClick = { sendSlideKey(HidKeyMap.KEY_B, 30, "Blank Screen") },
                        shape = RoundedCornerShape(99.dp),
                        color = Color(0xFF1C1E23),
                        border = BorderStroke(1.dp, Color(0xFF3E424D)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("wear_slides_blank")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("B", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }
        }

        WearMouseSurface.MEDIA -> {
            Column(
                modifier = Modifier.widthIn(max = bodyMaxWidth),
                verticalArrangement = Arrangement.spacedBy(bodyGap, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = Color(0xFF17181C),
                    border = BorderStroke(1.dp, TelemetryAmber.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wear_media_playback_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = if (isTightWatch) 0.dp else 4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        WearCircleKeyButton(
                            icon = Icons.Filled.SkipPrevious,
                            label = "Previous track",
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSendKey(88, "Prev Track", BluetoothHidController.CONSUMER_PREV_TRACK)
                            },
                            testTag = "wear_media_prev"
                        )
                        Surface(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSendKey(85, "Play/Pause", BluetoothHidController.CONSUMER_PLAY_PAUSE)
                            },
                            shape = CircleShape,
                            color = TelemetryAmber,
                            modifier = Modifier
                                .size(primaryCircleSize)
                                .testTag("wear_media_playpause")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = "Play or pause",
                                    tint = ObsidianBg,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                        WearCircleKeyButton(
                            icon = Icons.Filled.SkipNext,
                            label = "Next track",
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSendKey(87, "Next Track", BluetoothHidController.CONSUMER_NEXT_TRACK)
                            },
                            testTag = "wear_media_next"
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    WearCircleKeyButton(
                        icon = Icons.AutoMirrored.Filled.VolumeDown,
                        label = "Vol -",
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSendKey(25, "Vol -", BluetoothHidController.CONSUMER_VOL_DOWN)
                        },
                        testTag = "wear_media_voldown"
                    )
                    WearCircleKeyButton(
                        icon = Icons.AutoMirrored.Filled.VolumeOff,
                        label = "Mute",
                        tint = TelemetryAmber,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSendKey(164, "Mute", BluetoothHidController.CONSUMER_MUTE)
                        },
                        testTag = "wear_media_mute"
                    )
                    WearCircleKeyButton(
                        icon = Icons.AutoMirrored.Filled.VolumeUp,
                        label = "Vol +",
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSendKey(24, "Vol +", BluetoothHidController.CONSUMER_VOL_UP)
                        },
                        testTag = "wear_media_volup"
                    )
                }
            }
        }

        WearMouseSurface.TOUCHPAD -> {
            Column(
                modifier = Modifier
                    .widthIn(max = bodyMaxWidth)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(bodyGap, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                WearTouchpadMini(
                    onMove = { dx, dy -> onDispatchPointerMove(dx, dy, 0) },
                    onScroll = { wheel -> onDispatchPointerMove(0, 0, wheel) },
                    onTapClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onDispatchMouseClick(BluetoothHidController.MOUSE_LEFT, "Tap L-Click")
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        onClick = { onDispatchMouseClick(BluetoothHidController.MOUSE_LEFT, "Left Click") },
                        shape = RoundedCornerShape(99.dp),
                        color = SignalCyan,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("wear_mouse_left_click")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("L Click", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = ObsidianBg, maxLines = 1)
                        }
                    }
                    Surface(
                        onClick = { onDispatchMouseClick(BluetoothHidController.MOUSE_RIGHT, "Right Click") },
                        shape = RoundedCornerShape(99.dp),
                        color = Color(0xFF252830),
                        border = BorderStroke(1.dp, Color(0xFF3E424D)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("wear_mouse_right_click")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("R Click", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                        }
                    }
                }
            }
        }

        WearMouseSurface.AIR_MOUSE -> {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .widthIn(max = bodyMaxWidth)
                    .fillMaxHeight(),
                contentPadding = PaddingValues(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                item {
                    WearPillButton(
                        label = if (airMouseActive) "Air Mouse: ON" else "Air Mouse: PAUSED",
                        icon = Icons.Filled.ScreenRotation,
                        containerColor = if (airMouseActive) MeshEmerald else Color(0xFF1C1E23),
                        contentColor = if (airMouseActive) ObsidianBg else Color.White,
                        onClick = {
                            val next = !airMouseActive
                            onSetAirMouseActive(next)
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onFeedback(if (next) "Tilt wrist to aim" else "Air Mouse paused")
                        },
                        testTag = "wear_air_mouse_toggle"
                    )
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            onClick = { onDispatchMouseClick(BluetoothHidController.MOUSE_LEFT, "Left Click") },
                            shape = RoundedCornerShape(99.dp),
                            color = SignalCyan,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("wear_mouse_left_click")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("L Click", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = ObsidianBg, maxLines = 1)
                            }
                        }
                        Surface(
                            onClick = { onDispatchMouseClick(BluetoothHidController.MOUSE_RIGHT, "Right Click") },
                            shape = RoundedCornerShape(99.dp),
                            color = Color(0xFF252830),
                            border = BorderStroke(1.dp, Color(0xFF3E424D)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("wear_mouse_right_click")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("R Click", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                            }
                        }
                    }
                }

                item {
                    val speedLabel = when (airMouseSpeedLevel) {
                        0 -> "Slow"
                        2 -> "Fast"
                        else -> "Norm"
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            onClick = onCycleAirMouseSpeed,
                            shape = RoundedCornerShape(99.dp),
                            color = Color(0xFF1C1E23),
                            border = BorderStroke(1.dp, SignalCyan.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("wear_air_mouse_speed_btn")
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            ) {
                                Icon(Icons.Filled.Speed, contentDescription = null, tint = SignalCyan, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(speedLabel, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                            }
                        }
                        Surface(
                            onClick = onRecenterAirMouse,
                            shape = RoundedCornerShape(99.dp),
                            color = Color(0xFF1C1E23),
                            border = BorderStroke(1.dp, MeshEmerald.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("wear_air_mouse_recenter_btn")
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            ) {
                                Icon(Icons.Filled.MyLocation, contentDescription = null, tint = MeshEmerald, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Center", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            onClick = { onDispatchPointerMove(0, 0, 2) },
                            shape = RoundedCornerShape(99.dp),
                            color = Color(0xFF252830),
                            border = BorderStroke(1.dp, Color(0xFF3E424D)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("wear_mouse_scroll_up")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Scroll Up", tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        }
                        Surface(
                            onClick = { onDispatchPointerMove(0, 0, -2) },
                            shape = RoundedCornerShape(99.dp),
                            color = Color(0xFF252830),
                            border = BorderStroke(1.dp, Color(0xFF3E424D)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("wear_mouse_scroll_down")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Scroll Down", tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }

                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color(0xFF17181C),
                        border = BorderStroke(
                            1.dp,
                            when {
                                isPinchHeld -> MeshEmerald
                                pinchClickEnabled -> SignalCyan.copy(alpha = 0.7f)
                                else -> Color(0xFF32353E)
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            WearPillButton(
                                label = when {
                                    isPinchHeld -> "HOLDING LEFT (Tap)"
                                    pinchClickEnabled -> "Pinch: ${pinchMode.shortLabel}"
                                    else -> "Pinch Gesture: OFF"
                                },
                                icon = Icons.Filled.PanToolAlt,
                                containerColor = when {
                                    isPinchHeld -> MeshEmerald
                                    pinchClickEnabled -> SignalCyan
                                    else -> Color(0xFF252830)
                                },
                                contentColor = if (isPinchHeld || pinchClickEnabled) ObsidianBg else Color.White,
                                onClick = onTogglePinchOrReleaseHold,
                                testTag = "wear_double_pinch_toggle"
                            )
                            Text(
                                text = "${pinchMode.shortLabel} • Evts: $pinchClickCount",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            WearImpulseMeter(levelProvider = impulseLevelProvider)
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                PinchGestureMode.entries.chunked(2).forEach { rowModes ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        rowModes.forEach { mode ->
                                            val selected = pinchMode == mode
                                            Surface(
                                                onClick = { onSelectPinchMode(mode) },
                                                shape = RoundedCornerShape(99.dp),
                                                color = if (selected) TelemetryAmber else Color(0xFF252830),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("wear_pinch_mode_${mode.name.lowercase()}")
                                            ) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier.padding(horizontal = 6.dp)
                                                ) {
                                                    Text(
                                                        text = mode.shortLabel,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (selected) ObsidianBg else Color.White,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    WearPillButton(
                        label = if (showRawSensors) "Hide Raw Sensors" else "Live Raw Sensors",
                        icon = Icons.Filled.Sensors,
                        containerColor = if (showRawSensors) TelemetryAmber else Color(0xFF1C1E23),
                        contentColor = if (showRawSensors) ObsidianBg else Color.White,
                        onClick = onToggleRawSensors,
                        testTag = "wear_raw_sensors_toggle"
                    )
                }

                if (showRawSensors) {
                    item {
                        WearSensorMiniLab(
                            samples = sensorSamples,
                            latest = latestSample,
                            peakAccel = peakAccel,
                            thresholdMs2 = thresholdMs2,
                            onStepThreshold = onStepThreshold,
                            onResetPeak = onResetPeak
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun WearBottomDockBar(
    isMouseSubScreen: Boolean,
    dockHeight: Dp,
    dockSideOffset: Dp,
    activeTab: WearTab,
    onSelectTab: (WearTab) -> Unit,
    mouseSurface: WearMouseSurface,
    mouseBezelScrollsWheel: Boolean,
    remoteBezelControlsVolume: Boolean,
    slidesBezelControlsSlides: Boolean,
    onToggleBezelMode: () -> Unit,
    onBackToPicker: () -> Unit,
    onSwitchToAirMouse: () -> Unit,
    onSwitchToTouchpad: () -> Unit
) {
    if (!isMouseSubScreen) {
        val tabs = WearTab.entries
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(dockHeight)
        ) {
            tabs.forEachIndexed { idx, tab ->
                val selected = activeTab == tab
                val slotModifier = when (idx) {
                    0 -> Modifier
                        .align(Alignment.TopCenter)
                        .offset(x = -dockSideOffset)
                    1 -> Modifier.align(Alignment.BottomCenter)
                    else -> Modifier
                        .align(Alignment.TopCenter)
                        .offset(x = dockSideOffset)
                }
                Surface(
                    onClick = { onSelectTab(tab) },
                    shape = CircleShape,
                    color = if (selected) SignalCyan else Color(0xFF1F2127),
                    border = BorderStroke(
                        1.dp,
                        if (selected) SignalCyan else Color(0xFF363943)
                    ),
                    modifier = slotModifier
                        .size(48.dp)
                        .testTag("wear_tab_${tab.name.lowercase()}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = if (selected) ObsidianBg else Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    } else {
        val bezelActive = when (mouseSurface) {
            WearMouseSurface.MEDIA -> remoteBezelControlsVolume
            WearMouseSurface.SLIDES -> slidesBezelControlsSlides
            else -> mouseBezelScrollsWheel
        }
        val bezelIcon = when (mouseSurface) {
            WearMouseSurface.MEDIA -> if (bezelActive) Icons.AutoMirrored.Filled.VolumeUp else Icons.Filled.ViewCarousel
            WearMouseSurface.SLIDES -> if (bezelActive) Icons.Filled.Slideshow else Icons.Filled.ViewCarousel
            else -> if (bezelActive) Icons.Filled.Mouse else Icons.Filled.ViewCarousel
        }
        val bezelLabel = when (mouseSurface) {
            WearMouseSurface.MEDIA -> if (bezelActive) "Vol" else "Tabs"
            WearMouseSurface.SLIDES -> if (bezelActive) "Slides" else "Tabs"
            else -> if (bezelActive) "Wheel" else if (mouseSurface == WearMouseSurface.AIR_MOUSE) "Page" else "Tabs"
        }
        val bezelAccent = when (mouseSurface) {
            WearMouseSurface.SLIDES -> Color(0xFFF8A8BC)
            else -> SignalCyan
        }
        val bezelTestTag = when (mouseSurface) {
            WearMouseSurface.MEDIA -> "wear_media_bezel_mode_toggle"
            WearMouseSurface.SLIDES -> "wear_slides_bezel_mode_toggle"
            else -> "wear_mouse_bezel_mode_toggle"
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(dockHeight)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(x = -dockSideOffset)
            ) {
                WearCircleKeyButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    label = "Back to selector",
                    onClick = onBackToPicker,
                    testTag = "wear_mouse_back_to_picker"
                )
            }
            Surface(
                onClick = onToggleBezelMode,
                shape = CircleShape,
                color = if (bezelActive) bezelAccent.copy(alpha = 0.22f) else Color(0xFF1C1E23),
                border = BorderStroke(1.2.dp, if (bezelActive) bezelAccent else Color(0xFF3E424D)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .size(48.dp)
                    .testTag(bezelTestTag)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = bezelIcon,
                        contentDescription = "Bezel mode: $bezelLabel",
                        tint = if (bezelActive) bezelAccent else Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(x = dockSideOffset)
            ) {
                when (mouseSurface) {
                    WearMouseSurface.TOUCHPAD, WearMouseSurface.SLIDES -> {
                        WearCircleKeyButton(
                            icon = Icons.Filled.ScreenRotation,
                            label = "Switch to Air Mouse",
                            tint = MeshEmerald,
                            onClick = onSwitchToAirMouse,
                            testTag = if (mouseSurface == WearMouseSurface.SLIDES) "wear_slides_switch_air_mouse" else "wear_switch_to_air_mouse"
                        )
                    }
                    else -> {
                        WearCircleKeyButton(
                            icon = Icons.Filled.TouchApp,
                            label = "Switch to Touchpad",
                            tint = SignalCyan,
                            onClick = onSwitchToTouchpad,
                            testTag = if (mouseSurface == WearMouseSurface.MEDIA) "wear_media_switch_touchpad" else "wear_switch_to_touchpad"
                        )
                    }
                }
            }
        }
    }
}
