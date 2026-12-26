package com.example.core.system

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.service.quicksettings.TileService
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.DockLinkApplication
import com.example.R
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Zero-permission OLED Blackout / Touch Lock screen.
 *
 * Renders pure `#000000` with minimum panel brightness and `FLAG_KEEP_SCREEN_ON` so audio
 * streaming, casting, and downloads stay uninterrupted while preventing OLED burn-in and
 * accidental taps. Double-tap or press-and-hold unlocks immediately.
 */
class OledBlackoutActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent?.action == ACTION_CLOSE) {
            finish()
            return
        }
        enableEdgeToEdge()
        isActive = true
        requestTileRefresh(this)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val lp = window.attributes
        lp.screenBrightness = 0.01f
        window.attributes = lp

        hideSystemBars()

        val app = application as? DockLinkApplication
        setContent {
            OledBlackoutScreen(
                statusLineProvider = {
                    val audioActive = app?.wifiAudioBridge?.state?.value?.isActive == true
                    val castActive = app?.castReceiverEngine?.state?.value?.running == true
                    when {
                        audioActive && castActive -> "Wi-Fi Audio & Cast Active"
                        audioActive -> "Wi-Fi Audio Streaming"
                        castActive -> "Cast Receiver Active"
                        else -> "OLED Touch Lock Active"
                    }
                },
                onUnlock = { finish() }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == ACTION_CLOSE) {
            finish()
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    override fun onDestroy() {
        isActive = false
        requestTileRefresh(this)
        super.onDestroy()
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    companion object {
        @Volatile
        var isActive: Boolean = false
            private set

        const val ACTION_CLOSE = "com.example.action.CLOSE_OLED_BLACKOUT"

        fun createLaunchIntent(context: Context): Intent =
            Intent(context, OledBlackoutActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }

        fun close(context: Context) {
            if (!isActive) return
            runCatching {
                context.startActivity(
                    Intent(context, OledBlackoutActivity::class.java).apply {
                        action = ACTION_CLOSE
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    }
                )
            }
        }

        fun requestTileRefresh(context: Context) {
            runCatching {
                TileService.requestListeningState(
                    context,
                    ComponentName(context, OledBlackoutTileService::class.java)
                )
            }
        }
    }
}

@Composable
private fun OledBlackoutScreen(
    statusLineProvider: () -> String,
    onUnlock: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var showHint by remember { mutableStateOf(true) }
    var hintTick by remember { mutableIntStateOf(0) }
    var lastBackPressMs by remember { mutableLongStateOf(0L) }
    var clockText by remember { mutableStateOf("") }
    var statusText by remember { mutableStateOf(statusLineProvider()) }
    var pixelShiftStep by remember { mutableIntStateOf(0) }

    // Auto-hide the dim lock hint after 2.4 seconds so the OLED screen goes 100% pure black.
    LaunchedEffect(hintTick) {
        showHint = true
        clockText = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        statusText = statusLineProvider()
        delay(2_400L)
        showHint = false
    }

    // Subtle pixel shift every time the hint wakes up so static pixels never linger in one spot.
    val shiftX = remember(pixelShiftStep) { ((pixelShiftStep % 5) - 2) * 18 }
    val shiftY = remember(pixelShiftStep) { (((pixelShiftStep / 5) % 5) - 2) * 24 }

    BackHandler {
        val now = System.currentTimeMillis()
        if (now - lastBackPressMs < 1_500L) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onUnlock()
        } else {
            lastBackPressMs = now
            pixelShiftStep++
            hintTick++
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("oled_blackout_surface")
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        pixelShiftStep++
                        hintTick++
                    },
                    onDoubleTap = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onUnlock()
                    },
                    onLongPress = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onUnlock()
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        AnimatedVisibility(
            visible = showHint,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Surface(
                color = Color(0xFF141414),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .offset { IntOffset(shiftX, shiftY) }
                    .padding(24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = stringResource(R.string.tile_oled_blackout_label),
                        tint = Color(0xFF707070),
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = clockText,
                        color = Color(0xFF8C8C8C),
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = statusText,
                        color = Color(0xFF666666),
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.oled_blackout_unlock_hint),
                        color = Color(0xFF555555),
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}
