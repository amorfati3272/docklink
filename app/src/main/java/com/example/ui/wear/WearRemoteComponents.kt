package com.example.ui.wear

import android.annotation.SuppressLint
import android.view.KeyEvent as AndroidKeyEvent
import android.view.MotionEvent
import android.view.View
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ui.icons.filled.TouchApp
import com.example.ui.theme.MeshEmerald
import com.example.ui.theme.SignalCyan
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
