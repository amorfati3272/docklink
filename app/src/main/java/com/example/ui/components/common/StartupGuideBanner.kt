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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DeckHeroBannerStyle
import com.example.ui.icons.filled.ExpandLess
import com.example.ui.icons.filled.ExpandMore
import com.example.ui.theme.ObsidianBg

/**
 * Top notification card styled to match Dock Deck banners with 6 detailed steps:
 * Steps 1–5: Walkthroughs of Dock, Link, Control, Stream, and Hub & Settings.
 * Step 6: Interactive device & service personalization (auto-disables desktop apps when no PC is selected).
 */
@Composable
fun StartupGuideDeckBanner(
    onDismiss: () -> Unit,
    heroBannerStyle: DeckHeroBannerStyle = DeckHeroBannerStyle.STUDIO_DEFAULT,
    customHeroBannerPath: String = "",
    initialSelectedDevices: Set<String> = emptySet(),
    initialSelectedServices: Set<String> = emptySet(),
    onApplySetup: ((devices: Set<String>, services: Set<String>, onResult: (String) -> Unit) -> Unit)? = null,
    maxExpandedContentHeight: Dp = 250.dp,
    modifier: Modifier = Modifier
) {
    var stepIndex by rememberSaveable { mutableIntStateOf(0) }
    var expanded by rememberSaveable { mutableStateOf(true) }
    var selectedDevices by remember { mutableStateOf(initialSelectedDevices) }
    var selectedServices by remember { mutableStateOf(initialSelectedServices) }
    var setupDirty by remember { mutableStateOf(false) }
    var appliedMessage by remember { mutableStateOf<String?>(null) }
    val bodyScrollState = rememberScrollState()

    LaunchedEffect(stepIndex) {
        bodyScrollState.scrollTo(0)
    }

    LaunchedEffect(initialSelectedDevices, initialSelectedServices) {
        if (!setupDirty) {
            selectedDevices = initialSelectedDevices
            selectedServices = initialSelectedServices
        }
    }

    val step = STARTUP_GUIDE_STEPS[stepIndex.coerceIn(0, STARTUP_GUIDE_STEPS.lastIndex)]
    val isFirst = stepIndex <= 0
    val isLast = stepIndex >= STARTUP_GUIDE_STEPS.lastIndex

    val lightTextSurface = deckBannerUsesLightSurface(heroBannerStyle)
    val bannerFg = if (lightTextSurface) MaterialTheme.colorScheme.onSurface else Color.White
    val bannerMutedFg = if (lightTextSurface) MaterialTheme.colorScheme.onSurfaceVariant else Color.White.copy(alpha = 0.80f)
    val bannerPillBg = if (lightTextSurface) MaterialTheme.colorScheme.surface.copy(alpha = 0.78f) else ObsidianBg.copy(alpha = 0.64f)

    val applySelectionsIfNeeded = {
        if (setupDirty && onApplySetup != null && (selectedDevices.isNotEmpty() || selectedServices.isNotEmpty())) {
            onApplySetup(selectedDevices, selectedServices) { msg ->
                appliedMessage = msg
            }
            setupDirty = false
        }
    }

    Surface(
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
                customHeroBannerPath = customHeroBannerPath,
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
                            text = step.badge,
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
                            maxLines = if (expanded) 5 else 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        AnimatedVisibility(visible = expanded) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = maxExpandedContentHeight)
                                    .verticalScroll(bodyScrollState)
                                    .testTag("startup_guide_scroll_body")
                            ) {
                                if (current.isInteractiveSetup) {
                                    StartupGuideSetupStepContent(
                                        selectedDevices = selectedDevices,
                                        selectedServices = selectedServices,
                                        appliedMessage = appliedMessage,
                                        onToggleDevice = { id ->
                                            selectedDevices = if (id in selectedDevices) selectedDevices - id else selectedDevices + id
                                            setupDirty = true
                                            appliedMessage = null
                                        },
                                        onToggleService = { id ->
                                            selectedServices = if (id in selectedServices) selectedServices - id else selectedServices + id
                                            setupDirty = true
                                            appliedMessage = null
                                        },
                                        onApplyNow = {
                                            onApplySetup?.invoke(selectedDevices, selectedServices) { msg ->
                                                appliedMessage = msg
                                            }
                                            setupDirty = false
                                        },
                                        fgColor = bannerFg,
                                        mutedFgColor = bannerMutedFg,
                                        surfaceBg = bannerPillBg
                                    )
                                } else {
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
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isFirst) {
                        IconButton(
                            onClick = { stepIndex = (stepIndex - 1).coerceAtLeast(0) },
                            modifier = Modifier.testTag("startup_guide_prev_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Previous guide step",
                                tint = bannerFg
                            )
                        }
                    }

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
                            if (step.isInteractiveSetup) {
                                applySelectionsIfNeeded()
                            }
                            if (isLast) onDismiss() else stepIndex += 1
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .width(104.dp)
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
