package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material.icons.Icons
import com.example.ui.icons.filled.DesktopWindows
import com.example.ui.icons.filled.LiveTv
import com.example.ui.icons.filled.SportsEsports
import com.example.ui.icons.filled.Wifi

private data class StartupGuideStep(
    val icon: ImageVector,
    val badge: String,
    val title: String,
    val summary: String,
    val bullets: List<String>
)

private val STARTUP_GUIDE_STEPS = listOf(
    StartupGuideStep(
        icon = Icons.Filled.LiveTv,
        badge = "STEP 1 OF 4",
        title = "Welcome to DockLink",
        summary = "Your all-in-one local remote, controller, display, and device-link deck.",
        bullets = listOf(
            "Dock: Live status of your connected phone, tablet, watch, or PC.",
            "Link: Two-way volume, media, display & Wear OS Data Layer sync.",
            "Control: Bluetooth HID, scrcpy control-only, VNC RFB, and virtual gamepads.",
            "Stream: Mirror Android displays or connect to PC remote desktop hosts."
        )
    ),
    StartupGuideStep(
        icon = Icons.Filled.Wifi,
        badge = "STEP 2 OF 4",
        title = "Connect Your Devices",
        summary = "Start on the same Wi-Fi, Tailnet, or WireGuard subnet — or pair over Bluetooth.",
        bullets = listOf(
            "Wireless ADB / scrcpy (SCP): Enable Wireless Debugging on your target and connect once from Dock.",
            "Bluetooth HID: Turn on HID in Control and pair your PC, TV, or tablet like a real keyboard/mouse/gamepad.",
            "Wear OS Sync: Keep the companion watch app open for live battery, display, and media controls."
        )
    ),
    StartupGuideStep(
        icon = Icons.Filled.DesktopWindows,
        badge = "STEP 3 OF 4",
        title = "Remote Desktop & Motion",
        summary = "Pick the right input transport for each PC or server.",
        bullets = listOf(
            "VNC: Connects over RFB with None or password auth for real mouse, wheel, keyboard & media input.",
            "Windows RDP: Uses the native FreeRDP bridge (NLA/TLS with certificate fingerprint verification) once native libs are built.",
            "Moonlight / Sunshine: Pair once with a PIN; ENet UDP control shares your calibrated DSU UDP (port 26760) 6-axis gyro feed."
        )
    ),
    StartupGuideStep(
        icon = Icons.Filled.SportsEsports,
        badge = "STEP 4 OF 4",
        title = "Shortcuts & Tips",
        summary = "Customize controllers, launch apps from the terminal, and replay this guide anytime.",
        bullets = listOf(
            "Controllers: Choose X360, DS4, DS5, or Switch Pro spoofing and tune deadzones, gyro, and triggers in Control.",
            "Built-in Terminal: Run open bt, open moonlight, open steam, or open settings from any tab's terminal button.",
            "Hub: Sections start collapsed to stay tidy. Open App Info & Credits anytime to replay this guide."
        )
    )
)

@Composable
fun StartupGuideDialog(
    onDismiss: () -> Unit
) {
    var stepIndex by rememberSaveable { mutableIntStateOf(0) }
    val step = STARTUP_GUIDE_STEPS[stepIndex.coerceIn(0, STARTUP_GUIDE_STEPS.lastIndex)]
    val isLast = stepIndex >= STARTUP_GUIDE_STEPS.lastIndex

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = step.badge,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        STARTUP_GUIDE_STEPS.indices.forEach { idx ->
                            Box(
                                modifier = Modifier
                                    .size(if (idx == stepIndex) 10.dp else 7.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (idx == stepIndex) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outlineVariant
                                    )
                            )
                        }
                    }
                }

                AnimatedContent(
                    targetState = step,
                    transitionSpec = { DockMotion.contentSwitch },
                    label = "startup_guide_step"
                ) { current ->
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = current.icon,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Text(
                                text = current.title,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = current.summary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            current.bullets.forEach { line ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 7.dp)
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.secondary)
                                    )
                                    Text(
                                        text = line,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(2.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("startup_guide_skip_btn")
                    ) {
                        Text("Skip")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (stepIndex > 0) {
                            OutlinedButton(
                                onClick = { stepIndex -= 1 },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("startup_guide_back_btn")
                            ) {
                                Text("Back")
                            }
                        }
                        Button(
                            onClick = {
                                if (isLast) onDismiss() else stepIndex += 1
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag(if (isLast) "startup_guide_done_btn" else "startup_guide_next_btn")
                        ) {
                            Text(if (isLast) "Get Started" else "Next")
                        }
                    }
                }
            }
        }
    }
}
