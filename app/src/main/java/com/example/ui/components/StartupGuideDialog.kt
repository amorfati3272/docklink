package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DeckHeroBannerStyle
import com.example.ui.icons.filled.DesktopWindows
import com.example.ui.icons.filled.ExpandLess
import com.example.ui.icons.filled.ExpandMore
import com.example.ui.icons.filled.LiveTv
import com.example.ui.icons.filled.SportsEsports
import com.example.ui.icons.filled.Wifi
import com.example.ui.theme.ObsidianBg

private data class StartupGuideStep(
    val icon: ImageVector,
    val title: String,
    val summary: String,
    val bullets: List<String>
)

private val STARTUP_GUIDE_STEPS = listOf(
    StartupGuideStep(
        icon = Icons.Filled.LiveTv,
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
        title = "Remote Desktop & Motion",
        summary = "Tap active mode chips to switch between internal ($) and external app (#) modes.",
        bullets = listOf(
            "VNC: Connects over RFB with None or password auth for real mouse, wheel, keyboard & media input.",
            "Windows RDP: Uses the native FreeRDP bridge (NLA/TLS with certificate verification) or external RDP client.",
            "Moonlight / Sunshine: Pair once with a PIN; ENet UDP control shares your calibrated DSU UDP (port 26760) 6-axis gyro feed."
        )
    ),
    StartupGuideStep(
        icon = Icons.Filled.SportsEsports,
        title = "Shortcuts & Tips",
        summary = "Customize controllers, launch apps from the terminal, and replay this guide anytime.",
        bullets = listOf(
            "Controllers: Choose X360, DS4, DS5, or Switch Pro spoofing and tune deadzones, gyro, and triggers in Control.",
            "Built-in Terminal: Run open bt, open moonlight, open steam, or open settings from any tab's terminal button.",
            "Hub: Sections start collapsed to stay tidy. Open App Info & Credits anytime to bring this guide back."
        )
    )
)

/**
 * Top notification card styled to match Dock Deck banners (Link / Control / Stream / Terminal),
 * replacing the blocking modal popup. Includes step cycling, inline expandable tips, and a
 * dedicated Dismiss action.
 */
@Composable
fun StartupGuideDeckBanner(
    onDismiss: () -> Unit,
    heroBannerStyle: DeckHeroBannerStyle = DeckHeroBannerStyle.STUDIO_DEFAULT,
    modifier: Modifier = Modifier
) {
    var stepIndex by rememberSaveable { mutableIntStateOf(0) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    val step = STARTUP_GUIDE_STEPS[stepIndex.coerceIn(0, STARTUP_GUIDE_STEPS.lastIndex)]
    val isLast = stepIndex >= STARTUP_GUIDE_STEPS.lastIndex

    val lightTextSurface = deckBannerUsesLightSurface(heroBannerStyle)
    val bannerFg = if (lightTextSurface) MaterialTheme.colorScheme.onSurface else Color.White
    val bannerMutedFg = if (lightTextSurface) MaterialTheme.colorScheme.onSurfaceVariant else Color.White.copy(alpha = 0.78f)
    val bannerPillBg = if (lightTextSurface) MaterialTheme.colorScheme.surface.copy(alpha = 0.72f) else ObsidianBg.copy(alpha = 0.58f)

    Surface(
        onClick = { expanded = !expanded },
        shape = MaterialTheme.shapes.extraLarge,
        color = if (lightTextSurface) MaterialTheme.colorScheme.surfaceContainer else ObsidianBg,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = DockMotion.sizeSpring)
            .testTag("startup_guide_deck_banner")
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            DeckBannerBackdrop(
                drawableRes = R.drawable.img_dock_hero_banner_1797562393701,
                contentDescription = "Startup guide banner backdrop",
                accentColor = MaterialTheme.colorScheme.primary,
                heroBannerStyle = heroBannerStyle,
                modifier = Modifier.matchParentSize()
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "GUIDE DECK",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            softWrap = false
                        )
                        TelemetryPill(
                            label = "STEP ${stepIndex + 1}/${STARTUP_GUIDE_STEPS.size}",
                            dotColor = MaterialTheme.colorScheme.primary
                        )
                    }
                    TextButton(
                        onClick = onDismiss,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        colors = ButtonDefaults.textButtonColors(contentColor = bannerMutedFg),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("startup_guide_dismiss_btn")
                    ) {
                        Text(
                            text = "Dismiss",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Dismiss guide",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                AnimatedContent(
                    targetState = step,
                    transitionSpec = { DockMotion.contentSwitch },
                    label = "startup_guide_banner_step"
                ) { current ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = current.summary,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = bannerFg,
                            maxLines = if (expanded) 4 else 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        AnimatedVisibility(visible = expanded) {
                            Column(
                                modifier = Modifier.padding(top = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                current.bullets.forEach { line ->
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .padding(top = 6.dp)
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary)
                                        )
                                        Text(
                                            text = line,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = bannerMutedFg
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = { expanded = !expanded },
                        shape = RoundedCornerShape(14.dp),
                        color = bannerPillBg,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("startup_guide_expand_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = step.icon,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = step.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = bannerFg,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = if (expanded) "Collapse guide details" else "Expand guide details",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Button(
                        onClick = {
                            if (isLast) onDismiss() else stepIndex += 1
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .width(108.dp)
                            .heightIn(min = 48.dp)
                            .testTag(if (isLast) "startup_guide_done_btn" else "startup_guide_next_btn")
                    ) {
                        Text(
                            text = if (isLast) "Got it" else "Next",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}
