package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.integrations.EcosystemLauncher
import com.example.core.link.transports.LinkTransportState
import com.example.core.link.transports.LinkTransportType
import com.example.core.model.AdbConnectionState
import com.example.core.model.CustomDockMode
import com.example.core.model.DeviceRole
import com.example.core.model.PinnedRemoteApp
import com.example.core.model.RemoteMode
import com.example.core.model.StreamTelemetry
import com.example.data.ControlDeckTransportScope
import com.example.data.DeckHeroBannerStyle
import com.example.data.StreamDeckModeScope
import com.example.data.TermuxDeckModeScope
import com.example.ui.DockUiState
import com.example.ui.components.link.iconVector
import com.example.ui.icons.automirrored.filled.OpenInNew
import com.example.ui.icons.filled.Apps
import com.example.ui.icons.filled.Keyboard
import com.example.ui.icons.filled.Link
import com.example.ui.icons.filled.Mouse
import com.example.ui.icons.filled.PlayCircle
import com.example.ui.icons.filled.SportsEsports
import com.example.ui.icons.filled.SwapHoriz
import com.example.ui.icons.filled.Terminal
import com.example.ui.icons.filled.TouchApp
import com.example.ui.icons.filled.Usb
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.ObsidianBg

private val DECK_ACTION_BUTTON_WIDTH = 124.dp

/**
 * Isolates child interactive controls (buttons, cycle pills, chips) so presses on them
 * activate ONLY the child ripple/click without triggering the enclosing deck card's ripple,
 * while leaving drag/scroll deltas unconsumed for the parent list.
 */
@Composable
internal fun ExcludeFromParentRipple(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier.pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    event.changes.forEach { change ->
                        if (change.changedToDown() || change.changedToUp()) {
                            change.consume()
                        }
                    }
                }
            }
        },
        content = content
    )
}

/**
 * Renders a Classic Banner card where the touch ripple is painted *above* [DeckBannerBackdrop]
 * covering the full deck card edge-to-edge whenever non-control regions are pressed, while
 * inner touch controls wrapped in [ExcludeFromParentRipple] never trigger the card ripple.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ClassicDeckBannerCard(
    drawableRes: Int,
    backdropDescription: String,
    accentColor: Color,
    lightTextSurface: Boolean,
    heroBannerStyle: DeckHeroBannerStyle,
    customHeroBannerPath: String,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    isTv: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val shape = MaterialTheme.shapes.extraLarge
    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        shape = shape,
        color = if (lightTextSurface) MaterialTheme.colorScheme.surfaceContainer else ObsidianBg,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.42f)),
        modifier = modifier
            .fillMaxWidth()
            .then(if (isTv) Modifier.tvFocusHighlight(shape = shape, focusColor = accentColor) else Modifier)
            .clip(shape)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                    onLongClick = if (onLongClick != null) {
                        {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLongClick()
                        }
                    } else null
                )
        ) {
            DeckBannerBackdrop(
                drawableRes = drawableRes,
                contentDescription = backdropDescription,
                accentColor = accentColor,
                heroBannerStyle = heroBannerStyle,
                customHeroBannerPath = customHeroBannerPath,
                modifier = Modifier.matchParentSize()
            )
            // Layer ripple cleanly ABOVE the opaque backdrop so the full card illuminates on press
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .indication(
                        interactionSource = interactionSource,
                        indication = ripple(color = accentColor)
                    )
            )
            content()
        }
    }
}

@Composable
fun DockHeroBanner(
    uiState: DockUiState,
    adbState: AdbConnectionState,
    connectedEndpoint: String?,
    isTv: Boolean,
    streamTelemetry: StreamTelemetry,
    pinnedCustomModes: List<CustomDockMode>,
    allCustomModes: List<CustomDockMode>,
    onCycleMode: () -> Unit,
    onSelectCustomMode: (CustomDockMode) -> Unit,
    onEditCustomMode: (CustomDockMode) -> Unit,
    onLaunchStream: () -> Unit,
    onOpenSettings: () -> Unit,
    streamDeckModeScope: StreamDeckModeScope = StreamDeckModeScope.ALL,
    heroBannerStyle: DeckHeroBannerStyle = DeckHeroBannerStyle.STUDIO_DEFAULT,
    customHeroBannerPath: String = "",
    onExpandDeck: () -> Unit = onCycleMode,
    onLongClick: (() -> Unit)? = null
) {
    val lightTextSurface = deckBannerUsesLightSurface(heroBannerStyle)
    val bannerFg = if (lightTextSurface) MaterialTheme.colorScheme.onSurface else Color.White
    val bannerMutedFg = if (lightTextSurface) MaterialTheme.colorScheme.onSurfaceVariant else Color.White.copy(alpha = 0.72f)
    val bannerPillBg = if (lightTextSurface) MaterialTheme.colorScheme.surface.copy(alpha = 0.72f) else ObsidianBg.copy(alpha = 0.55f)
    ClassicDeckBannerCard(
        drawableRes = R.drawable.img_dock_hero_banner_1797562393701,
        backdropDescription = stringResource(R.string.cd_hero_backdrop),
        accentColor = MaterialTheme.colorScheme.primary,
        lightTextSurface = lightTextSurface,
        heroBannerStyle = heroBannerStyle,
        customHeroBannerPath = customHeroBannerPath,
        onClick = onExpandDeck,
        onLongClick = onLongClick,
        isTv = isTv
    ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val streamBadgeLabel = when {
                    streamTelemetry.isStreaming -> stringResource(R.string.deck_badge_stream_live)
                    streamDeckModeScope == StreamDeckModeScope.ADB_MODES -> stringResource(R.string.deck_badge_adb_modes)
                    streamDeckModeScope == StreamDeckModeScope.REMOTE_DESKTOP -> stringResource(R.string.deck_badge_remote_pc)
                    else -> "ADB / PC"
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.deck_stream_eyebrow),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.deck_stream_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = bannerFg,
                            minLines = 2,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TelemetryPill(
                        label = streamBadgeLabel,
                        dotColor = if (streamTelemetry.isStreaming) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                    )
                }

                val activeCustomMode = remember(uiState.activeCustomModeId, allCustomModes) {
                    uiState.activeCustomModeId?.let { id -> allCustomModes.firstOrNull { it.id == id } }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ExcludeFromParentRipple(modifier = Modifier.weight(1f)) {
                        Surface(
                            onClick = onCycleMode,
                            shape = RoundedCornerShape(14.dp),
                            color = bannerPillBg,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("hero_cycle_stream_mode")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                val displayedMode = remember(uiState.streamConfig.mode, streamDeckModeScope) {
                                    val mode = uiState.streamConfig.mode
                                    when (streamDeckModeScope) {
                                        StreamDeckModeScope.ALL -> mode
                                        StreamDeckModeScope.ADB_MODES -> if (!mode.isPcRemote) mode else RemoteMode.VIRTUAL_DISPLAY
                                        StreamDeckModeScope.REMOTE_DESKTOP -> if (mode.isPcRemote) mode else RemoteMode.MOONLIGHT
                                    }
                                }
                                val modeIcon = when {
                                    activeCustomMode != null -> resolveCustomModeIcon(activeCustomMode.iconKey)
                                    else -> iconForRemoteMode(displayedMode)
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    if (activeCustomMode?.usesEmoji == true) {
                                        Text(
                                            text = activeCustomMode.emoji,
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                    } else {
                                        Icon(
                                            imageVector = modeIcon,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Text(
                                        text = activeCustomMode?.name ?: displayedMode.shortLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = bannerFg,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Filled.SwapHoriz,
                                    contentDescription = "Cycle stream mode",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    ExcludeFromParentRipple {
                        Button(
                            onClick = onLaunchStream,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .widthIn(min = DECK_ACTION_BUTTON_WIDTH, max = 168.dp)
                                .heightIn(min = 48.dp)
                                .testTag("hero_open_stream_button")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.deck_stream_action), fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        }
                    }
                }

                if (pinnedCustomModes.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        pinnedCustomModes.forEach { customMode ->
                            val selected = uiState.activeCustomModeId == customMode.id
                            ExcludeFromParentRipple {
                                Surface(
                                    onClick = {
                                        if (selected) onEditCustomMode(customMode)
                                        else onSelectCustomMode(customMode)
                                    },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                                } else {
                                    bannerPillBg
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary
                                    else bannerFg.copy(alpha = 0.22f)
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("dock_deck_custom_mode_${customMode.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (customMode.usesEmoji) {
                                        Text(
                                            text = customMode.emoji,
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    } else {
                                        Icon(
                                            imageVector = resolveCustomModeIcon(customMode.iconKey),
                                            contentDescription = null,
                                            tint = if (selected) MaterialTheme.colorScheme.primary else bannerFg,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = customMode.name,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = bannerFg,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                        Text(
                                            text = customMode.summaryLabel(),
                                            style = MonoTextStyle,
                                            color = bannerMutedFg,
                                            maxLines = 1,
                                            softWrap = false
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

internal enum class ControlLaunchOption(
    val id: String,
    val labelRes: Int,
    val description: String,
    val icon: ImageVector
) {
    MOUSE("mouse", R.string.control_opt_mouse, "Trackpad & Air Mouse pointer", Icons.Filled.Mouse),
    GAMEPAD("gamepad", R.string.control_opt_gamepad, "Virtual gamepad & macros", Icons.Filled.SportsEsports),
    KEYBOARD("keyboard", R.string.control_opt_keyboard, "Live typing & OS modifiers", Icons.Filled.Keyboard),
    MEDIA("media", R.string.control_opt_media, "Playback, volume & D-pad", Icons.Filled.PlayCircle),
    PASSTHROUGH("passthrough", R.string.control_opt_passthrough, "Share Input transport (USB/BT)", Icons.Filled.Usb);

    companion object {
        fun fromId(id: String?): ControlLaunchOption = when (id) {
            "trackpad", "air_mouse", "mouse" -> MOUSE
            else -> entries.firstOrNull { it.id == id } ?: MOUSE
        }

        fun optionsForScope(scope: ControlDeckTransportScope): List<ControlLaunchOption> = when (scope) {
            ControlDeckTransportScope.ALL -> entries
            ControlDeckTransportScope.ADB_CONTROL -> listOf(MOUSE, KEYBOARD, MEDIA, PASSTHROUGH)
            ControlDeckTransportScope.BT_CONTROL -> listOf(MOUSE, GAMEPAD, KEYBOARD, MEDIA)
            ControlDeckTransportScope.MOONLIGHT_CONTROL -> listOf(MOUSE, GAMEPAD, KEYBOARD, MEDIA)
        }
    }
}

@Composable
fun ControlDeckBanner(
    activeInputModeId: String,
    controlDeckTransportScope: ControlDeckTransportScope = ControlDeckTransportScope.BT_CONTROL,
    onCycleInputMode: (String) -> Unit,
    onOpenControl: (String) -> Unit,
    heroBannerStyle: DeckHeroBannerStyle = DeckHeroBannerStyle.STUDIO_DEFAULT,
    customHeroBannerPath: String = "",
    isTv: Boolean = false,
    onExpandDeck: () -> Unit = {},
    onLongClick: (() -> Unit)? = null
) {
    val lightTextSurface = deckBannerUsesLightSurface(heroBannerStyle)
    val bannerFg = if (lightTextSurface) MaterialTheme.colorScheme.onSurface else Color.White
    val bannerPillBg = if (lightTextSurface) MaterialTheme.colorScheme.surface.copy(alpha = 0.72f) else ObsidianBg.copy(alpha = 0.58f)
    val visibleOptions = remember(controlDeckTransportScope) {
        ControlLaunchOption.optionsForScope(controlDeckTransportScope)
    }
    val activeOption = remember(activeInputModeId, visibleOptions) {
        val parsed = ControlLaunchOption.fromId(activeInputModeId)
        if (parsed in visibleOptions) parsed else visibleOptions.first()
    }
    val scopeDescription = stringResource(
        when (controlDeckTransportScope) {
            ControlDeckTransportScope.ADB_CONTROL -> R.string.deck_control_desc_adb
            ControlDeckTransportScope.BT_CONTROL -> R.string.deck_control_desc_bt
            ControlDeckTransportScope.MOONLIGHT_CONTROL -> R.string.deck_control_desc_remote
            ControlDeckTransportScope.ALL -> R.string.deck_control_desc_all
        }
    )

    ClassicDeckBannerCard(
        drawableRes = R.drawable.img_deck_control_bg,
        backdropDescription = stringResource(R.string.cd_control_deck_backdrop),
        accentColor = MaterialTheme.colorScheme.secondary,
        lightTextSurface = lightTextSurface,
        heroBannerStyle = heroBannerStyle,
        customHeroBannerPath = customHeroBannerPath,
        onClick = onExpandDeck,
        onLongClick = onLongClick,
        isTv = isTv
    ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.deck_control_eyebrow),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = scopeDescription,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = bannerFg,
                            minLines = 2,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TelemetryPill(
                        label = controlDeckTransportScope.shortBadge,
                        dotColor = MaterialTheme.colorScheme.secondary
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ExcludeFromParentRipple(modifier = Modifier.weight(1f)) {
                        TapCycleStripSurface(
                            shape = RoundedCornerShape(14.dp),
                            color = bannerPillBg,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)),
                            stripChoices = visibleOptions.map { opt ->
                                StripChoice(
                                    id = opt.id,
                                    label = stringResource(opt.labelRes),
                                    selected = opt.id == activeOption.id,
                                    icon = opt.icon,
                                    onSelect = { onCycleInputMode(opt.id) }
                                )
                            },
                            onClick = {
                                val idx = visibleOptions.indexOf(activeOption)
                                val next = visibleOptions[(idx + 1).mod(visibleOptions.size)]
                                onCycleInputMode(next.id)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("control_deck_cycle_mode")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = activeOption.icon,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = stringResource(activeOption.labelRes),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = bannerFg,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Filled.SwapHoriz,
                                    contentDescription = "Cycle control input mode",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    ExcludeFromParentRipple {
                        Button(
                            onClick = { onOpenControl(activeOption.id) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary
                            ),
                            modifier = Modifier
                                .widthIn(min = DECK_ACTION_BUTTON_WIDTH, max = 168.dp)
                                .heightIn(min = 48.dp)
                                .testTag("control_deck_open_button")
                        ) {
                            Icon(Icons.Filled.TouchApp, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.deck_control_action), fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
    }
}

internal data class TerminalLaunchOption(
    val id: String,
    val label: String,
    val badge: String,
    val isEmbedded: Boolean,
    val packageName: String? = null,
    val isInstalled: Boolean = true
)

internal fun buildTerminalLaunchOptions(
    isAdbLive: Boolean,
    termuxInstalled: Boolean,
    termuxApps: List<EcosystemLauncher.InstalledAppOption>,
    termuxDeckModeScope: TermuxDeckModeScope
): List<TerminalLaunchOption> {
    val embeddedOption = TerminalLaunchOption(
        id = "embedded",
        label = "Terminal",
        badge = if (isAdbLive) "ADB LIVE" else "BUILT-IN",
        isEmbedded = true,
        isInstalled = true
    )
    val externalOptions = when {
        termuxApps.isNotEmpty() -> termuxApps.map { app ->
            val isOfficial = app.packageName == EcosystemLauncher.PKG_TERMUX
            TerminalLaunchOption(
                id = "pkg:${app.packageName}",
                label = app.appName,
                badge = if (isOfficial) "APP" else "FORK",
                isEmbedded = false,
                packageName = app.packageName,
                isInstalled = true
            )
        }
        termuxInstalled -> listOf(
            TerminalLaunchOption(
                id = "pkg:${EcosystemLauncher.PKG_TERMUX}",
                label = "Termux",
                badge = "APP",
                isEmbedded = false,
                packageName = EcosystemLauncher.PKG_TERMUX,
                isInstalled = true
            )
        )
        else -> listOf(
            TerminalLaunchOption(
                id = "get_termux",
                label = "Get Termux",
                badge = "APP",
                isEmbedded = false,
                packageName = null,
                isInstalled = false
            )
        )
    }
    return when (termuxDeckModeScope) {
        TermuxDeckModeScope.EMBEDDED_ONLY -> listOf(embeddedOption)
        TermuxDeckModeScope.EXTERNAL_AND_FORKS -> externalOptions
        TermuxDeckModeScope.ALL -> listOf(embeddedOption) + externalOptions
    }
}

@Composable
fun TerminalDeckBanner(
    adbState: AdbConnectionState,
    connectedEndpoint: String?,
    lastTerminalLine: String?,
    termuxInstalled: Boolean,
    termuxApps: List<EcosystemLauncher.InstalledAppOption> = emptyList(),
    selectedTerminalModeId: String = "embedded",
    termuxDeckModeScope: TermuxDeckModeScope = TermuxDeckModeScope.ALL,
    onSelectTerminalMode: (String) -> Unit = {},
    onExpandTerminal: () -> Unit,
    onLaunchEmbeddedTerminal: () -> Unit = onExpandTerminal,
    onOpenTermux: () -> Unit,
    onOpenTermuxPackage: (String?) -> Unit = { onOpenTermux() },
    heroBannerStyle: DeckHeroBannerStyle = DeckHeroBannerStyle.STUDIO_DEFAULT,
    customHeroBannerPath: String = "",
    isTv: Boolean = false,
    onLongClick: (() -> Unit)? = null
) {
    val lightTextSurface = deckBannerUsesLightSurface(heroBannerStyle)
    val bannerFg = if (lightTextSurface) MaterialTheme.colorScheme.onSurface else Color.White
    val bannerPillBg = if (lightTextSurface) MaterialTheme.colorScheme.surface.copy(alpha = 0.72f) else ObsidianBg.copy(alpha = 0.58f)
    val isAdbLive = adbState == AdbConnectionState.CONNECTED

    val launchOptions = remember(isAdbLive, termuxInstalled, termuxApps, termuxDeckModeScope) {
        buildTerminalLaunchOptions(
            isAdbLive = isAdbLive,
            termuxInstalled = termuxInstalled,
            termuxApps = termuxApps,
            termuxDeckModeScope = termuxDeckModeScope
        )
    }

    val activeOption = remember(launchOptions, selectedTerminalModeId) {
        launchOptions.firstOrNull { it.id == selectedTerminalModeId } ?: launchOptions.first()
    }
    val canCycle = launchOptions.size > 1
    val statusBadge = when {
        activeOption.isEmbedded && isAdbLive -> stringResource(R.string.deck_badge_adb_live)
        activeOption.isEmbedded -> stringResource(R.string.deck_badge_cli_ready)
        activeOption.isInstalled -> activeOption.badge
        else -> stringResource(R.string.terminal_chip_get_termux).uppercase()
    }

    ClassicDeckBannerCard(
        drawableRes = R.drawable.img_deck_terminal_bg,
        backdropDescription = stringResource(R.string.cd_terminal_deck_backdrop),
        accentColor = MaterialTheme.colorScheme.tertiary,
        lightTextSurface = lightTextSurface,
        heroBannerStyle = heroBannerStyle,
        customHeroBannerPath = customHeroBannerPath,
        onClick = onExpandTerminal,
        onLongClick = onLongClick,
        isTv = isTv,
        modifier = Modifier.testTag("terminal_deck_banner")
    ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.deck_terminal_eyebrow),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                        Text(
                            text = stringResource(R.string.deck_terminal_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = bannerFg,
                            minLines = 2,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TelemetryPill(
                        label = statusBadge,
                        dotColor = if (isAdbLive || !activeOption.isEmbedded) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.tertiary
                        }
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ExcludeFromParentRipple(modifier = Modifier.weight(1f)) {
                        Surface(
                            onClick = {
                                if (canCycle) {
                                    val next = launchOptions[(launchOptions.indexOf(activeOption) + 1) % launchOptions.size]
                                    onSelectTerminalMode(next.id)
                                } else if (!activeOption.isEmbedded) {
                                    onOpenTermuxPackage(activeOption.packageName)
                                } else {
                                    onExpandTerminal()
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = bannerPillBg,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("terminal_deck_cycle_mode")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = if (activeOption.isEmbedded) {
                                            Icons.Filled.Terminal
                                        } else {
                                            Icons.AutoMirrored.Filled.OpenInNew
                                        },
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = activeOption.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = bannerFg,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.width(6.dp))
                                Icon(
                                    imageVector = if (canCycle) Icons.Filled.SwapHoriz else Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = if (canCycle) "Switch terminal mode" else "Open ${activeOption.label}",
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    ExcludeFromParentRipple {
                        Button(
                            onClick = {
                                if (activeOption.isEmbedded) {
                                    onLaunchEmbeddedTerminal()
                                } else {
                                    onOpenTermuxPackage(activeOption.packageName)
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.tertiary,
                                contentColor = MaterialTheme.colorScheme.onTertiary
                            ),
                            modifier = Modifier
                                .widthIn(min = DECK_ACTION_BUTTON_WIDTH, max = 168.dp)
                                .heightIn(min = 48.dp)
                                .testTag("terminal_deck_open_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Terminal,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.deck_terminal_action),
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

@Composable
fun LinkDeckBanner(
    linkTransportState: LinkTransportState,
    adbState: AdbConnectionState,
    connectedEndpoint: String?,
    activeDeviceName: String = "",
    activeDeviceRole: DeviceRole = DeviceRole.OTHER,
    activeDeviceSubtitle: String = "",
    deviceCount: Int = 0,
    heroBannerStyle: DeckHeroBannerStyle = DeckHeroBannerStyle.STUDIO_DEFAULT,
    customHeroBannerPath: String = "",
    isTv: Boolean = false,
    onCycleTransport: () -> Unit,
    onOpenLink: () -> Unit,
    onExpandDeck: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    val lightTextSurface = deckBannerUsesLightSurface(heroBannerStyle)
    val bannerFg = if (lightTextSurface) MaterialTheme.colorScheme.onSurface else Color.White
    val bannerPillBg = if (lightTextSurface) MaterialTheme.colorScheme.surface.copy(alpha = 0.72f) else ObsidianBg.copy(alpha = 0.58f)
    val isConnected = linkTransportState.isDirectPeerConnected ||
        linkTransportState.isControllingLocalDevice ||
        adbState == AdbConnectionState.CONNECTED
    val selectedTransport = linkTransportState.selectedTransport
    val statusBadge = when {
        linkTransportState.isControllingLocalDevice -> stringResource(R.string.deck_badge_local)
        isConnected -> stringResource(R.string.deck_badge_live)
        else -> selectedTransport.badgeTag
    }

    ClassicDeckBannerCard(
        drawableRes = R.drawable.img_deck_link_bg,
        backdropDescription = stringResource(R.string.cd_link_deck_backdrop),
        accentColor = MaterialTheme.colorScheme.primary,
        lightTextSurface = lightTextSurface,
        heroBannerStyle = heroBannerStyle,
        customHeroBannerPath = customHeroBannerPath,
        onClick = onExpandDeck,
        onLongClick = onLongClick,
        isTv = isTv,
        modifier = Modifier.testTag("link_deck_banner")
    ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.deck_link_eyebrow),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.deck_link_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = bannerFg,
                            minLines = 2,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TelemetryPill(
                        label = statusBadge,
                        dotColor = if (isConnected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ExcludeFromParentRipple(modifier = Modifier.weight(1f)) {
                        TapCycleStripSurface(
                            shape = RoundedCornerShape(14.dp),
                            color = bannerPillBg,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                            stripChoices = LinkTransportType.cycleOrder.map { mode ->
                                StripChoice(
                                    id = mode.id,
                                    label = mode.shortLabel,
                                    selected = mode == selectedTransport,
                                    icon = mode.iconVector(),
                                    onSelect = { onCycleTransport() }
                                )
                            },
                            onClick = onCycleTransport,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("link_deck_cycle_transport")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = selectedTransport.iconVector(),
                                        contentDescription = selectedTransport.title,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = selectedTransport.shortLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = bannerFg,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Filled.SwapHoriz,
                                    contentDescription = "Change connection type",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    ExcludeFromParentRipple {
                        Button(
                            onClick = onOpenLink,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .widthIn(min = DECK_ACTION_BUTTON_WIDTH, max = 168.dp)
                                .heightIn(min = 48.dp)
                                .testTag("link_deck_open_button")
                        ) {
                            Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.deck_link_action), fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
    }
}

@Composable
fun AppsDeckBanner(
    pinnedApps: List<PinnedRemoteApp>,
    connectedEndpoint: String?,
    heroBannerStyle: DeckHeroBannerStyle = DeckHeroBannerStyle.STUDIO_DEFAULT,
    customHeroBannerPath: String = "",
    isTv: Boolean = false,
    onLaunchApp: (PinnedRemoteApp) -> Unit,
    onExpandDeck: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    val lightTextSurface = deckBannerUsesLightSurface(heroBannerStyle)
    val bannerFg = if (lightTextSurface) MaterialTheme.colorScheme.onSurface else Color.White
    val bannerPillBg = if (lightTextSurface) MaterialTheme.colorScheme.surface.copy(alpha = 0.72f) else ObsidianBg.copy(alpha = 0.58f)
    val accent = MaterialTheme.colorScheme.secondary
    val quickApps = remember(pinnedApps) { pinnedApps.take(4) }
    var selectedSlotIndex by remember(quickApps.size) { mutableIntStateOf(0) }
    val safeIndex = if (quickApps.isEmpty()) 0 else selectedSlotIndex.coerceIn(0, quickApps.lastIndex)
    val selectedApp = quickApps.getOrNull(safeIndex)
    val isSelectedOnline = selectedApp != null && connectedEndpoint == "${selectedApp.deviceHost}:${selectedApp.adbPort}"

    ClassicDeckBannerCard(
        drawableRes = R.drawable.img_deck_apps_bg,
        backdropDescription = "Apps Deck backdrop",
        accentColor = accent,
        lightTextSurface = lightTextSurface,
        heroBannerStyle = heroBannerStyle,
        customHeroBannerPath = customHeroBannerPath,
        onClick = onExpandDeck,
        onLongClick = onLongClick,
        isTv = isTv,
        modifier = Modifier.testTag("apps_deck_banner")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.deck_apps_eyebrow),
                        style = MaterialTheme.typography.labelMedium,
                        color = accent
                    )
                    Text(
                        text = selectedApp?.let {
                            "${it.label} · ${it.deviceName}"
                        } ?: stringResource(R.string.deck_apps_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = bannerFg,
                        minLines = 2,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TelemetryPill(
                    label = when {
                        pinnedApps.isEmpty() -> stringResource(R.string.deck_badge_empty)
                        isSelectedOnline -> stringResource(R.string.deck_badge_online)
                        else -> stringResource(R.string.deck_badge_pinned_count, pinnedApps.size)
                    },
                    dotColor = if (isSelectedOnline) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (quickApps.isEmpty()) {
                    ExcludeFromParentRipple(modifier = Modifier.weight(1f)) {
                        Surface(
                            onClick = onExpandDeck,
                            shape = RoundedCornerShape(14.dp),
                            color = bannerPillBg,
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.50f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("apps_deck_empty_slot")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Apps,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.deck_apps_empty),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = bannerFg,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        quickApps.forEachIndexed { idx, app ->
                            val isSelected = idx == safeIndex
                            ExcludeFromParentRipple {
                                Surface(
                                    onClick = { selectedSlotIndex = idx },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) accent.copy(alpha = 0.28f) else bannerPillBg,
                                    border = BorderStroke(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) accent else accent.copy(alpha = 0.42f)
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("apps_deck_slot_$idx")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Text(
                                            text = app.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = bannerFg,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                ExcludeFromParentRipple {
                    Button(
                        onClick = {
                            if (selectedApp != null) onLaunchApp(selectedApp) else onExpandDeck()
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        modifier = Modifier
                            .widthIn(min = DECK_ACTION_BUTTON_WIDTH, max = 168.dp)
                            .heightIn(min = 48.dp)
                            .testTag("apps_deck_open_button")
                    ) {
                        Icon(
                            imageVector = if (selectedApp != null) Icons.Filled.PlayArrow else Icons.Filled.Apps,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.deck_apps_action),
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

