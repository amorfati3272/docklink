package com.example.ui.wear

import android.annotation.SuppressLint
import android.os.SystemClock
import android.view.KeyEvent as AndroidKeyEvent
import android.view.MotionEvent
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import com.example.ui.icons.automirrored.filled.NavigateBefore
import com.example.ui.icons.automirrored.filled.NavigateNext
import com.example.ui.icons.automirrored.filled.VolumeDown
import com.example.ui.icons.automirrored.filled.VolumeOff
import com.example.ui.icons.automirrored.filled.VolumeUp
import com.example.ui.icons.filled.Bluetooth
import com.example.ui.icons.filled.BluetoothConnected
import com.example.ui.icons.filled.Bolt
import com.example.ui.icons.filled.Cast
import androidx.compose.material.icons.filled.Close
import com.example.ui.icons.filled.DesktopWindows
import com.example.ui.icons.filled.Fullscreen
import com.example.ui.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Home
import com.example.ui.icons.filled.Hub
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import com.example.ui.icons.filled.Language
import com.example.ui.icons.filled.Link
import com.example.ui.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Lock
import com.example.ui.icons.filled.Mic
import com.example.ui.icons.filled.Mouse
import com.example.ui.icons.filled.MyLocation
import com.example.ui.icons.filled.PanToolAlt
import com.example.ui.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PlayArrow
import com.example.ui.icons.filled.PowerSettingsNew
import com.example.ui.icons.filled.ScreenRotation
import com.example.ui.icons.filled.Sensors
import androidx.compose.material.icons.filled.Settings
import com.example.ui.icons.filled.SkipNext
import com.example.ui.icons.filled.SkipPrevious
import com.example.ui.icons.filled.Slideshow
import com.example.ui.icons.filled.Speed
import com.example.ui.icons.filled.SportsEsports
import com.example.ui.icons.filled.Stop
import com.example.ui.icons.filled.SwapHoriz
import com.example.ui.icons.filled.Sync
import com.example.ui.icons.filled.Dashboard
import com.example.ui.icons.filled.TouchApp
import com.example.ui.icons.filled.Tune
import com.example.ui.icons.filled.Videocam
import com.example.ui.icons.filled.ViewCarousel
import com.example.ui.icons.filled.VpnLock
import com.example.ui.icons.filled.Watch
import com.example.ui.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.hid.BluetoothHidController
import com.example.core.hid.BluetoothHidState
import com.example.core.hid.HidKeyMap
import com.example.core.link.DarkModeState
import com.example.core.link.DeviceLinkState
import com.example.core.link.DndMode
import com.example.core.link.RingerMode
import com.example.core.link.VolumeStreamType
import com.example.core.link.transports.DiscoveredLinkPeer
import com.example.core.link.transports.LinkTransportState
import com.example.core.model.AdbConnectionState
import com.example.core.model.RemoteMode
import com.example.core.model.StreamTelemetry
import com.example.core.power.BatteryPowerMode
import com.example.core.power.PowerBudgetState
import com.example.core.wear.AirMouseSensorController
import com.example.core.wear.PinchGestureMode
import com.example.core.wear.SensorTelemetrySample
import com.example.core.wear.WatchQuickShortcut
import com.example.core.wear.WearHubClient
import com.example.core.wear.WearHubSnapshot
import com.example.data.DockSettings
import com.example.ui.DockUiState
import com.example.ui.components.WearSensorMiniLab
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.MeshEmerald
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.TelemetryAmber
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt


@SuppressLint("ClickableViewAccessibility")
@Composable
internal fun WearTouchpadMini(
    onMove: (dx: Int, dy: Int) -> Unit,
    onScroll: (wheel: Int) -> Unit,
    onTapClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val latestMove by rememberUpdatedState(onMove)
    val latestScroll by rememberUpdatedState(onScroll)
    val latestTap by rememberUpdatedState(onTapClick)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFF141519),
        border = BorderStroke(1.dp, SignalCyan.copy(alpha = 0.55f)),
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .testTag("wear_touchpad_surface")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Subtle center guide (left 78% pointer zone)
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(end = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Filled.TouchApp,
                    contentDescription = null,
                    tint = SignalCyan.copy(alpha = 0.55f),
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "TOUCHPAD",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            // Subtle right-edge scroll indicator strip (right 22% scroll zone)
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width(24.dp)
                    .background(SignalCyan.copy(alpha = 0.08f))
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowUp,
                    contentDescription = null,
                    tint = SignalCyan.copy(alpha = 0.65f),
                    modifier = Modifier.size(14.dp)
                )
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = null,
                    tint = SignalCyan.copy(alpha = 0.65f),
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
internal fun WearPillButton(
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
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun WearCircleKeyButton(
    icon: ImageVector,
    label: String,
    tint: Color = Color.White,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color(0xFF252830),
        border = BorderStroke(1.dp, Color(0xFF3E424D)),
        modifier = Modifier
            .size(48.dp)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
internal fun WearSurfaceSelectCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFF17181C),
        border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun WearCompactModeTile(
    title: String,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFF17181C),
        border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.65f)),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = accentColor,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun WearImpulseMeter(levelProvider: () -> Float) {
    val level = levelProvider().coerceIn(0.04f, 1f)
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
                .background(if (level > 0.72f) MeshEmerald else SignalCyan)
        )
    }
}
