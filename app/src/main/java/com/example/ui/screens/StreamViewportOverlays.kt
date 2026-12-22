package com.example.ui.screens

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.model.StreamTelemetry
import com.example.ui.icons.filled.CenterFocusStrong
import com.example.ui.icons.filled.PictureInPictureAlt
import com.example.ui.theme.MonoTextStyle
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

internal const val VIEWPORT_PREFS_NAME = "docklink_viewport_prefs"
internal const val KEY_GESTURE_HINT_DISMISSED = "gesture_hint_dismissed"

/**
 * Glanceable translucent status pill rendered inside the live viewport.
 * Collapsed shows latency, FPS, and codec. Tapping expands full telemetry details.
 */
@Composable
internal fun ViewportLiveStatusStrip(
    telemetry: StreamTelemetry,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    modifier: Modifier = Modifier
) {
    val latencyColor = when {
        telemetry.decodeLatencyMs <= 0f -> MaterialTheme.colorScheme.secondary
        telemetry.decodeLatencyMs <= 16f -> MaterialTheme.colorScheme.secondary
        telemetry.decodeLatencyMs <= 32f -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.error
    }
    val codecShort = remember(telemetry.codecName) {
        telemetry.codecName
            .substringBefore(" ")
            .ifBlank { "Live" }
            .take(10)
    }
    val summary = buildString {
        if (telemetry.decodeLatencyMs > 0f) {
            append("${"%.0f".format(telemetry.decodeLatencyMs)}ms · ")
        }
        if (telemetry.fps > 0f) {
            append("${"%.0f".format(telemetry.fps)} FPS · ")
        }
        append(codecShort)
    }

    Surface(
        onClick = onToggleExpanded,
        shape = RoundedCornerShape(99.dp),
        color = Color.Black.copy(alpha = 0.56f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag("viewport_live_status_strip")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(latencyColor)
                )
                Text(
                    text = summary,
                    style = MonoTextStyle,
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
            AnimatedVisibility(visible = expanded) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    if (telemetry.videoWidth > 0 && telemetry.videoHeight > 0) {
                        Text(
                            text = "${telemetry.videoWidth}×${telemetry.videoHeight}",
                            style = MonoTextStyle,
                            color = Color.White.copy(alpha = 0.82f),
                            maxLines = 1
                        )
                    }
                    if (telemetry.bitrateMbps > 0f) {
                        Text(
                            text = "${"%.1f".format(telemetry.bitrateMbps)} Mbps",
                            style = MonoTextStyle,
                            color = Color.White.copy(alpha = 0.82f),
                            maxLines = 1
                        )
                    }
                    if (telemetry.totalFrames > 0L) {
                        Text(
                            text = "${telemetry.totalFrames}f",
                            style = MonoTextStyle,
                            color = Color.White.copy(alpha = 0.72f),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

/**
 * Translucent quick-action corner buttons (PiP + Screenshot) for live video sessions.
 * Keeps full 48.dp touch targets while keeping the visual circles compact.
 */
@Composable
internal fun ViewportCornerQuickActions(
    showPip: Boolean,
    showScreenshot: Boolean,
    onEnterPipMode: () -> Unit,
    onCaptureScreenshot: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showScreenshot) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onCaptureScreenshot)
                    .testTag("viewport_screenshot_btn")
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.56f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.CenterFocusStrong,
                            contentDescription = "Capture screenshot",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
        if (showPip) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onEnterPipMode)
                    .testTag("viewport_pip_btn")
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.56f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.PictureInPictureAlt,
                            contentDescription = "Enter Picture-in-Picture",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Faint fading first-launch gesture hint pill shown once on a live video viewport.
 */
@Composable
internal fun ViewportGestureHintPill(
    visible: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(visible) {
        if (visible) {
            delay(5200L)
            onDismiss()
        }
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(260)),
        exit = fadeOut(tween(500)),
        modifier = modifier
    ) {
        Surface(
            onClick = onDismiss,
            shape = RoundedCornerShape(99.dp),
            color = Color.Black.copy(alpha = 0.50f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("viewport_gesture_hint_pill")
        ) {
            Text(
                text = "Pinch to zoom · Two-finger tap for menu",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.86f),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
            )
        }
    }
}

/**
 * Animated handshake progress strip showing current connection stage (e.g. Pairing → Video → Audio).
 */
@Composable
internal fun ViewportConnectionStageCues(
    stages: List<String>,
    activeIndex: Int,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "stage_pulse")
    val pulseAlpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "stage_pulse_alpha"
    )
    var dots by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(450L)
            dots = (dots + 1) % 3
        }
    }

    Row(
        modifier = modifier
            .widthIn(max = 360.dp)
            .clip(RoundedCornerShape(99.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f))
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .testTag("viewport_connection_stage_cues"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        stages.forEachIndexed { idx, label ->
            val isCompleted = idx < activeIndex
            val isActive = idx == activeIndex
            val dotColor by animateColorAsState(
                targetValue = when {
                    isCompleted -> MaterialTheme.colorScheme.secondary
                    isActive -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.outlineVariant
                },
                label = "stage_dot_color_$idx"
            )
            val textColor by animateColorAsState(
                targetValue = when {
                    isCompleted -> MaterialTheme.colorScheme.onSurface
                    isActive -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                },
                label = "stage_text_color_$idx"
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .alpha(if (isActive) pulseAlpha else 1f)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Text(
                    text = if (isActive) "$label${".".repeat(dots + 1)}" else label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                    color = textColor,
                    maxLines = 1,
                    softWrap = false
                )
            }
            if (idx < stages.lastIndex) {
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .width(14.dp)
                        .height(1.5.dp)
                        .background(
                            if (idx < activeIndex) MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)
                            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                        )
                )
                Spacer(Modifier.width(8.dp))
            }
        }
    }
}

/**
 * Saves a viewport screenshot into Pictures/DockLink using zero-permission MediaStore (API 29+).
 */
internal fun saveViewportBitmapToGallery(context: Context, bitmap: Bitmap): Result<String> {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
        return Result.failure(UnsupportedOperationException("Screenshot saving requires Android 10 or newer"))
    }
    return runCatching {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val displayName = "DockLink_$timestamp.png"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/DockLink")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: error("Unable to create image entry in gallery")
        try {
            val out: OutputStream = resolver.openOutputStream(uri)
                ?: error("Unable to open gallery output stream")
            out.use {
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) {
                    "Failed to encode PNG screenshot"
                }
            }
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            displayName
        } catch (t: Throwable) {
            resolver.delete(uri, null, null)
            throw t
        }
    }
}
