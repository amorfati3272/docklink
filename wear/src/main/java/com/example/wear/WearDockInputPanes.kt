package com.example.wear

import android.annotation.SuppressLint
import android.view.MotionEvent
import android.view.View
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.core.hid.BluetoothHidController
import com.example.core.hid.HidKeyMap
import com.example.core.wear.PinchGestureMode
import com.example.ui.icons.automirrored.filled.NavigateBefore
import com.example.ui.icons.automirrored.filled.NavigateNext
import com.example.ui.icons.automirrored.filled.VolumeDown
import com.example.ui.icons.automirrored.filled.VolumeOff
import com.example.ui.icons.automirrored.filled.VolumeUp
import com.example.ui.icons.filled.MyLocation
import com.example.ui.icons.filled.PanToolAlt
import com.example.ui.icons.filled.ScreenRotation
import com.example.ui.icons.filled.SkipNext
import com.example.ui.icons.filled.SkipPrevious
import com.example.ui.icons.filled.Slideshow
import com.example.ui.icons.filled.Speed
import com.example.ui.icons.filled.TouchApp
import kotlin.math.roundToInt

@Composable
internal fun WearDockInputPanes(
    surface: WearDockSurface,
    onSelectSurface: (WearDockSurface) -> Unit,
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
    haptics: HapticFeedback,
    onFeedback: (String?) -> Unit,
    onSendMediaOrKey: (keyCode: Int, label: String, hidConsumerUsage: Int?, linkMediaAction: String?) -> Unit,
    onHidKeyTap: (Byte, Byte) -> Unit,
    onDispatchPointerMove: (dx: Int, dy: Int, wheel: Int) -> Unit,
    onDispatchMouseClick: (buttonBit: Int, sourceLabel: String) -> Unit,
    onRecenterAirMouse: () -> Unit
) {
    AnimatedContent(
        targetState = surface,
        transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(100)) },
        label = "wear_dock_surface"
    ) { activeSurface ->
    when (activeSurface) {
        WearDockSurface.PICKER -> {
            Column(
                modifier = Modifier.widthIn(max = bodyMaxWidth),
                verticalArrangement = Arrangement.spacedBy(bodyGap, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(bodyGap)
                ) {
                    WearDockModeTile(
                        title = "Touchpad",
                        icon = Icons.Filled.TouchApp,
                        accent = WearConsolePalette.SignalCyan,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSetAirMouseActive(false)
                            onSelectSurface(WearDockSurface.TOUCHPAD)
                            onFeedback(null)
                        },
                        testTag = "wear_select_touchpad",
                        modifier = Modifier.weight(1f).heightIn(min = pickerTileHeight)
                    )
                    WearDockModeTile(
                        title = "Air Mouse",
                        icon = Icons.Filled.ScreenRotation,
                        accent = WearConsolePalette.MeshEmerald,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSetAirMouseActive(true)
                            onSelectSurface(WearDockSurface.AIR_MOUSE)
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
                    WearDockModeTile(
                        title = "Media",
                        icon = Icons.Filled.PlayArrow,
                        accent = WearConsolePalette.TelemetryAmber,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSetAirMouseActive(false)
                            onSelectSurface(WearDockSurface.MEDIA)
                            onFeedback(null)
                        },
                        testTag = "wear_select_media",
                        modifier = Modifier.weight(1f).heightIn(min = pickerTileHeight)
                    )
                    WearDockModeTile(
                        title = "Slides",
                        icon = Icons.Filled.Slideshow,
                        accent = WearConsolePalette.SlidesPink,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSetAirMouseActive(false)
                            onSelectSurface(WearDockSurface.SLIDES)
                            onFeedback(null)
                        },
                        testTag = "wear_select_slides",
                        modifier = Modifier.weight(1f).heightIn(min = pickerTileHeight)
                    )
                }
            }
        }

        WearDockSurface.TOUCHPAD -> {
            Column(
                modifier = Modifier
                    .widthIn(max = bodyMaxWidth)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(bodyGap, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                WearStandaloneTouchpad(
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
                        color = WearConsolePalette.SignalCyan,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("wear_mouse_left_click")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                "L Click",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = WearConsolePalette.ObsidianBg,
                                maxLines = 1
                            )
                        }
                    }
                    Surface(
                        onClick = { onDispatchMouseClick(BluetoothHidController.MOUSE_RIGHT, "Right Click") },
                        shape = RoundedCornerShape(99.dp),
                        color = WearConsolePalette.CardElevated,
                        border = BorderStroke(1.dp, WearConsolePalette.CardBorder),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("wear_mouse_right_click")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                "R Click",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        WearDockSurface.AIR_MOUSE -> {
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
                    WearActionPillButton(
                        label = if (airMouseActive) "Air Mouse: ON" else "Air Mouse: PAUSED",
                        icon = Icons.Filled.ScreenRotation,
                        containerColor = if (airMouseActive) WearConsolePalette.MeshEmerald else WearConsolePalette.CardElevated,
                        contentColor = if (airMouseActive) WearConsolePalette.ObsidianBg else Color.White,
                        onClick = {
                            val next = !airMouseActive
                            onSetAirMouseActive(next)
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onFeedback(if (next) "Tilt wrist to aim" else "Air Mouse paused")
                        },
                        testTag = "wear_airmouse_toggle"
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
                            color = WearConsolePalette.SignalCyan,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("wear_mouse_left_click")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("L Click", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = WearConsolePalette.ObsidianBg, maxLines = 1)
                            }
                        }
                        Surface(
                            onClick = { onDispatchMouseClick(BluetoothHidController.MOUSE_RIGHT, "Right Click") },
                            shape = RoundedCornerShape(99.dp),
                            color = WearConsolePalette.CardElevated,
                            border = BorderStroke(1.dp, WearConsolePalette.CardBorder),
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
                            color = WearConsolePalette.CardBg,
                            border = BorderStroke(1.dp, WearConsolePalette.SignalCyan.copy(alpha = 0.55f)),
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
                                Icon(Icons.Filled.Speed, contentDescription = null, tint = WearConsolePalette.SignalCyan, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(speedLabel, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                            }
                        }
                        Surface(
                            onClick = onRecenterAirMouse,
                            shape = RoundedCornerShape(99.dp),
                            color = WearConsolePalette.CardBg,
                            border = BorderStroke(1.dp, WearConsolePalette.MeshEmerald.copy(alpha = 0.55f)),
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
                                Icon(Icons.Filled.MyLocation, contentDescription = null, tint = WearConsolePalette.MeshEmerald, modifier = Modifier.size(16.dp))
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
                            color = WearConsolePalette.CardElevated,
                            border = BorderStroke(1.dp, WearConsolePalette.CardBorder),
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
                            color = WearConsolePalette.CardElevated,
                            border = BorderStroke(1.dp, WearConsolePalette.CardBorder),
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
                        color = WearConsolePalette.CardBg,
                        border = BorderStroke(
                            1.dp,
                            when {
                                isPinchHeld -> WearConsolePalette.MeshEmerald
                                pinchClickEnabled -> WearConsolePalette.SignalCyan.copy(alpha = 0.7f)
                                else -> WearConsolePalette.CardBorder
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            WearActionPillButton(
                                label = when {
                                    isPinchHeld -> "HOLDING LEFT (Tap)"
                                    pinchClickEnabled -> "Pinch: ${pinchMode.shortLabel}"
                                    else -> "Pinch Gesture: OFF"
                                },
                                icon = Icons.Filled.PanToolAlt,
                                containerColor = when {
                                    isPinchHeld -> WearConsolePalette.MeshEmerald
                                    pinchClickEnabled -> WearConsolePalette.SignalCyan
                                    else -> WearConsolePalette.CardElevated
                                },
                                contentColor = if (isPinchHeld || pinchClickEnabled) WearConsolePalette.ObsidianBg else Color.White,
                                onClick = onTogglePinchOrReleaseHold,
                                testTag = "wear_double_pinch_toggle"
                            )
                            Text(
                                text = "${pinchMode.shortLabel} • Evts: $pinchClickCount",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF9BA8B8)
                            )
                            val level = impulseLevelProvider().coerceIn(0.04f, 1f)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(Color(0xFF2E313B))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(level)
                                        .fillMaxHeight()
                                        .background(if (level > 0.72f) WearConsolePalette.MeshEmerald else WearConsolePalette.SignalCyan)
                                )
                            }
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                PinchGestureMode.entries.chunked(2).forEach { pair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        pair.forEach { mode ->
                                            val selected = pinchMode == mode
                                            Surface(
                                                onClick = { onSelectPinchMode(mode) },
                                                shape = RoundedCornerShape(99.dp),
                                                color = if (selected) WearConsolePalette.TelemetryAmber else WearConsolePalette.CardElevated,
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
                                                        color = if (selected) WearConsolePalette.ObsidianBg else Color.White,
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
            }
        }

        WearDockSurface.MEDIA -> {
            Column(
                modifier = Modifier.widthIn(max = bodyMaxWidth),
                verticalArrangement = Arrangement.spacedBy(bodyGap, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = WearConsolePalette.CardBg,
                    border = BorderStroke(1.dp, WearConsolePalette.TelemetryAmber.copy(alpha = 0.5f)),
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
                        WearCircleIconButton(
                            icon = Icons.Filled.SkipPrevious,
                            label = "Previous track",
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSendMediaOrKey(88, "Prev Track", BluetoothHidController.CONSUMER_PREV_TRACK, "previous")
                            },
                            testTag = "wear_media_prev"
                        )
                        Surface(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSendMediaOrKey(85, "Play/Pause", BluetoothHidController.CONSUMER_PLAY_PAUSE, "play_pause")
                            },
                            shape = CircleShape,
                            color = WearConsolePalette.TelemetryAmber,
                            modifier = Modifier
                                .size(primaryCircleSize)
                                .testTag("wear_media_play")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = "Play or pause",
                                    tint = WearConsolePalette.ObsidianBg,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                        WearCircleIconButton(
                            icon = Icons.Filled.SkipNext,
                            label = "Next track",
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSendMediaOrKey(87, "Next Track", BluetoothHidController.CONSUMER_NEXT_TRACK, "next")
                            },
                            testTag = "wear_media_next"
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    WearCircleIconButton(
                        icon = Icons.AutoMirrored.Filled.VolumeDown,
                        label = "Volume down",
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSendMediaOrKey(25, "Vol -", BluetoothHidController.CONSUMER_VOL_DOWN, "vol_down")
                        },
                        testTag = "wear_vol_down"
                    )
                    WearCircleIconButton(
                        icon = Icons.AutoMirrored.Filled.VolumeOff,
                        label = "Mute audio",
                        tint = WearConsolePalette.TelemetryAmber,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSendMediaOrKey(164, "Mute", BluetoothHidController.CONSUMER_MUTE, null)
                        },
                        testTag = "wear_media_mute"
                    )
                    WearCircleIconButton(
                        icon = Icons.AutoMirrored.Filled.VolumeUp,
                        label = "Volume up",
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSendMediaOrKey(24, "Vol +", BluetoothHidController.CONSUMER_VOL_UP, "vol_up")
                        },
                        testTag = "wear_vol_up"
                    )
                }
            }
        }

        WearDockSurface.SLIDES -> {
            fun sendSlideKey(hidUsage: Byte, androidKeyCode: Int, label: String) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                if (isHidConnected) {
                    onHidKeyTap(hidUsage, 0)
                    onFeedback("$label (BT HID)")
                } else {
                    onSendMediaOrKey(androidKeyCode, label, null, null)
                }
            }
            Column(
                modifier = Modifier.widthIn(max = bodyMaxWidth),
                verticalArrangement = Arrangement.spacedBy(bodyGap, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = WearConsolePalette.CardBg,
                    border = BorderStroke(1.dp, WearConsolePalette.SlidesPink.copy(alpha = 0.5f)),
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
                        WearCircleIconButton(
                            icon = Icons.AutoMirrored.Filled.NavigateBefore,
                            label = "Previous slide",
                            onClick = { sendSlideKey(HidKeyMap.KEY_LEFT, 21, "Prev Slide") },
                            testTag = "wear_slides_prev"
                        )
                        Surface(
                            onClick = { sendSlideKey(HidKeyMap.KEY_RIGHT, 22, "Next Slide") },
                            shape = CircleShape,
                            color = WearConsolePalette.SlidesPink,
                            modifier = Modifier
                                .size(primaryCircleSize)
                                .testTag("wear_slides_next")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.NavigateNext,
                                    contentDescription = "Next slide",
                                    tint = WearConsolePalette.ObsidianBg,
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
                    listOf(
                        Triple("F5", HidKeyMap.KEY_F5, WearConsolePalette.MeshEmerald to 135),
                        Triple("Esc", HidKeyMap.KEY_ESC, WearConsolePalette.AlertCoral to 111),
                        Triple("B", HidKeyMap.KEY_B, Color.White to 30)
                    ).forEach { (txt, hidKey, stylePair) ->
                        val (accent, androidCode) = stylePair
                        Surface(
                            onClick = { sendSlideKey(hidKey, androidCode, "Slide $txt") },
                            shape = RoundedCornerShape(99.dp),
                            color = WearConsolePalette.CardBg,
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("wear_slides_${txt.lowercase()}")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(txt, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = accent)
                            }
                        }
                    }
                }
            }
        }
    }
    }
}

@SuppressLint("ClickableViewAccessibility")
@Composable
internal fun WearStandaloneTouchpad(
    onMove: (dx: Int, dy: Int) -> Unit,
    onScroll: (wheel: Int) -> Unit,
    onTapClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val latestMove by rememberUpdatedState(onMove)
    val latestScroll by rememberUpdatedState(onScroll)
    val latestTap by rememberUpdatedState(onTapClick)

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = WearConsolePalette.CardBg,
        border = BorderStroke(1.dp, WearConsolePalette.SignalCyan.copy(alpha = 0.45f)),
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .testTag("wear_touchpad_surface")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            WearConsolePalette.SignalCyan.copy(alpha = 0.08f),
                            WearConsolePalette.CardBg
                        )
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(end = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.TouchApp,
                    contentDescription = null,
                    tint = WearConsolePalette.SignalCyan.copy(alpha = 0.65f),
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "TRACKPAD",
                    style = WearConsolePalette.MonoStyle,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = WearConsolePalette.SubText
                )
            }
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width(24.dp)
                    .background(WearConsolePalette.SignalCyan.copy(alpha = 0.10f))
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowUp,
                    contentDescription = "Scroll zone up",
                    tint = WearConsolePalette.SignalCyan.copy(alpha = 0.75f),
                    modifier = Modifier.size(14.dp)
                )
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = "Scroll zone down",
                    tint = WearConsolePalette.SignalCyan.copy(alpha = 0.75f),
                    modifier = Modifier.size(14.dp)
                )
            }
            AndroidView(
                factory = { ctx ->
                    View(ctx).apply {
                        var lastX = 0f
                        var lastY = 0f
                        var remX = 0f
                        var remY = 0f
                        var scrollRemY = 0f
                        var isEdgeScroll = false
                        var downTime = 0L
                        var totalTravelSq = 0f
                        val tapSlopSq = 18f * 18f
                        setOnTouchListener { v, event ->
                            v.parent?.requestDisallowInterceptTouchEvent(true)
                            when (event.actionMasked) {
                                MotionEvent.ACTION_DOWN -> {
                                    lastX = event.x
                                    lastY = event.y
                                    remX = 0f
                                    remY = 0f
                                    scrollRemY = 0f
                                    isEdgeScroll = v.width > 0 && event.x >= v.width * 0.78f
                                    downTime = event.eventTime
                                    totalTravelSq = 0f
                                }
                                MotionEvent.ACTION_MOVE -> {
                                    val dxRaw = event.x - lastX
                                    val dyRaw = event.y - lastY
                                    totalTravelSq += dxRaw * dxRaw + dyRaw * dyRaw
                                    lastX = event.x
                                    lastY = event.y
                                    if (isEdgeScroll) {
                                        scrollRemY += dyRaw
                                        val stepPx = 18f
                                        val ticks = (scrollRemY / stepPx).toInt()
                                        if (ticks != 0) {
                                            scrollRemY -= ticks * stepPx
                                            latestScroll((-ticks).coerceIn(-6, 6))
                                        }
                                    } else {
                                        remX += dxRaw * 1.6f
                                        remY += dyRaw * 1.6f
                                        val dx = remX.roundToInt().coerceIn(-127, 127)
                                        val dy = remY.roundToInt().coerceIn(-127, 127)
                                        if (dx != 0 || dy != 0) {
                                            remX -= dx
                                            remY -= dy
                                            latestMove(dx, dy)
                                        }
                                    }
                                }
                                MotionEvent.ACTION_UP -> {
                                    if (!isEdgeScroll && event.eventTime - downTime < 220L && totalTravelSq < tapSlopSq) {
                                        latestTap()
                                    }
                                    isEdgeScroll = false
                                    v.parent?.requestDisallowInterceptTouchEvent(false)
                                }
                                MotionEvent.ACTION_CANCEL -> {
                                    isEdgeScroll = false
                                    v.parent?.requestDisallowInterceptTouchEvent(false)
                                }
                            }
                            true
                        }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
internal fun WearDockModeTile(
    title: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = WearConsolePalette.CardBg,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            accent.copy(alpha = 0.16f),
                            WearConsolePalette.CardBg
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun WearActionPillButton(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(99.dp),
        colors = ButtonDefaults.buttonColors(containerColor = containerColor, contentColor = contentColor),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(text = label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun WearCircleIconButton(
    icon: ImageVector,
    label: String,
    tint: Color = Color.White,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = WearConsolePalette.CardElevated,
        border = BorderStroke(1.dp, WearConsolePalette.CardBorder),
        modifier = Modifier
            .size(48.dp)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
        }
    }
}
