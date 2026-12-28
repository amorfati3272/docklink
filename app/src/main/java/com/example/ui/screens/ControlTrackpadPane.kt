package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.hid.BluetoothHidController
import com.example.core.model.RemoteMode
import com.example.data.DockSettings
import com.example.data.TrackpadAccelCurve
import com.example.data.VolumeKeyClickMode
import com.example.ui.components.SettingOptionChipStrip
import com.example.ui.components.SettingToggleChip
import com.example.ui.components.TouchpadButtonLayout
import com.example.ui.components.TouchpadExtrasToolbarRow
import com.example.ui.components.TouchpadModifierRailPosition
import com.example.ui.components.TouchpadNumpadOverlay
import com.example.ui.components.TouchpadStickyModifierRail
import com.example.ui.components.TrackpadSurface
import com.example.ui.icons.filled.CenterFocusStrong
import com.example.ui.icons.filled.Mouse
import com.example.ui.icons.filled.SwapHoriz
import com.example.ui.icons.filled.SwapVert
import com.example.ui.icons.filled.Touchpad
import com.example.ui.icons.filled.Tune
import com.example.ui.theme.MonoTextStyle
import androidx.compose.runtime.mutableStateOf

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ControlTrackpadPane(
    airMouseMode: Boolean,
    onToggleAirMouseMode: () -> Unit,
    airMouseSensitivity: Float,
    onAirMouseSensitivityChange: (Float) -> Unit,
    trackpadSensitivity: Float,
    onTrackpadSensitivityChange: (Float) -> Unit,
    speedPanelExpanded: Boolean,
    onToggleSpeedPanel: () -> Unit,
    showPhysicalButtons: Boolean,
    onTogglePhysicalButtons: () -> Unit,
    settings: DockSettings,
    onSetNaturalScroll: (Boolean) -> Unit,
    onSetVolumeKeyClickMode: (VolumeKeyClickMode) -> Unit = {},
    onSetTrackpadAccelCurve: (TrackpadAccelCurve) -> Unit = {},
    onRecenterAirMouse: () -> Unit,
    dragLocked: Boolean,
    onDragLockedChange: (Boolean) -> Unit = {},
    onUnlockDrag: () -> Unit,
    longPressHeld: Boolean,
    onLongPressHeldChange: (Boolean) -> Unit,
    touchpadLeftHeld: Boolean,
    onTouchpadLeftHeldChange: (Boolean) -> Unit,
    airMouseLeftHeld: Boolean,
    onAirMouseLeftHeldChange: (Boolean) -> Unit,
    volumeLeftPressed: Boolean,
    volumeRightPressed: Boolean,
    showRecenteredBadge: Boolean,
    useRelativeMouse: Boolean,
    transport: ControlTransport,
    activeRdMode: RemoteMode,
    onHidMove: (Int, Int, Int) -> Unit,
    onScrcpyMove: (Int, Int, Int) -> Unit,
    onDispatchRdInput: (RemoteMode, String) -> Unit,
    effectiveMouseMove: (Int, Int, Int) -> Unit,
    effectiveMouseClick: (Int) -> Unit,
    effectiveSetMouseButton: (Int, Boolean) -> Unit,
    effectiveZoomWheel: (Int) -> Unit,
    onAdbTap: (Float, Float) -> Unit,
    onAdbSwipe: (Float, Float, Float, Float) -> Unit,
    onAdbKey: (Int) -> Unit,
    showTopToolbar: Boolean = true,
    ctrlHeld: Boolean = false,
    altHeld: Boolean = false,
    shiftHeld: Boolean = false,
    metaHeld: Boolean = false,
    onToggleCtrl: () -> Unit = {},
    onToggleAlt: () -> Unit = {},
    onToggleShift: () -> Unit = {},
    onToggleMeta: () -> Unit = {},
    onSendKeyWithStickyMods: (hidUsage: Byte, adbKeyCode: Int?) -> Unit = { _, adb -> if (adb != null) onAdbKey(adb) },
    onHidKeyTap: (hidUsage: Byte, hidMods: Byte) -> Unit = { usage, _ -> onSendKeyWithStickyMods(usage, null) },
    onOpenRadialMenu: () -> Unit = {},
    mouseLayout: com.example.ui.components.MouseLayoutVariant = com.example.ui.components.MouseLayoutVariant.TRACKPAD,
    onSelectMouseLayout: (com.example.ui.components.MouseLayoutVariant) -> Unit = {},
    buttonLayout: TouchpadButtonLayout = when (mouseLayout) {
        com.example.ui.components.MouseLayoutVariant.CLICKPAD -> TouchpadButtonLayout.NONE
        else -> if (showPhysicalButtons) TouchpadButtonLayout.THREE else TouchpadButtonLayout.NONE
    },
    onButtonLayoutChange: (TouchpadButtonLayout) -> Unit = {}
) {
    val effectiveTrackpadSensitivity = if (mouseLayout == com.example.ui.components.MouseLayoutVariant.PRECISION) {
        (trackpadSensitivity * 0.45f).coerceAtLeast(0.2f)
    } else {
        trackpadSensitivity
    }
    var modifierRailPos by remember(mouseLayout) {
        mutableStateOf(
            if (mouseLayout == com.example.ui.components.MouseLayoutVariant.LEFT_HAND) {
                TouchpadModifierRailPosition.LEFT
            } else {
                TouchpadModifierRailPosition.OFF
            }
        )
    }
    var numpadVisible by remember { mutableStateOf(false) }
    var localButtonLayout by remember(buttonLayout) {
        mutableStateOf(buttonLayout)
    }
    val haptics = LocalHapticFeedback.current
    val latestNaturalScroll by rememberUpdatedState(settings.naturalScroll)
    val latestTransport by rememberUpdatedState(transport)
    val latestActiveRdMode by rememberUpdatedState(activeRdMode)
    val latestOnHidMove by rememberUpdatedState(onHidMove)
    val latestOnScrcpyMove by rememberUpdatedState(onScrcpyMove)
    val latestOnDispatchRdInput by rememberUpdatedState(onDispatchRdInput)
    val latestOnRecenterAirMouse by rememberUpdatedState(onRecenterAirMouse)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (showTopToolbar) {
        // Compact Pinned Trackpad / Air Mouse Toolbar (fitted full-width row, no horizontal sliding)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Merged Trackpad / Air Mouse mode chip — tap to switch
            Surface(
                onClick = onToggleAirMouseMode,
                shape = RoundedCornerShape(10.dp),
                color = if (airMouseMode) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(
                    1.dp,
                    if (airMouseMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .weight(1.48f)
                    .heightIn(min = 48.dp)
                    .testTag("control_mode_toggle_chip")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (airMouseMode) Icons.Filled.Mouse else Icons.Filled.Touchpad,
                        contentDescription = null,
                        tint = if (airMouseMode) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(
                            if (airMouseMode) R.string.control_mode_air_mouse else R.string.control_mode_trackpad
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (airMouseMode) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.Filled.SwapHoriz,
                        contentDescription = stringResource(R.string.control_switch_mouse_mode_cd),
                        tint = if (airMouseMode) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            val activeSensitivity = if (airMouseMode) airMouseSensitivity else trackpadSensitivity
            Surface(
                onClick = onToggleSpeedPanel,
                shape = RoundedCornerShape(10.dp),
                color = if (speedPanelExpanded) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(
                    1.dp,
                    if (speedPanelExpanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .weight(0.78f)
                    .heightIn(min = 48.dp)
                    .testTag("control_speed_toggle_chip")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = null,
                        tint = if (speedPanelExpanded) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "${"%.1f".format(activeSensitivity)}x",
                        style = MonoTextStyle,
                        color = if (speedPanelExpanded) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            if (!airMouseMode) {
                Surface(
                    onClick = onTogglePhysicalButtons,
                    shape = RoundedCornerShape(10.dp),
                    color = if (showPhysicalButtons) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(
                        1.dp,
                        if (showPhysicalButtons) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .weight(0.92f)
                        .heightIn(min = 48.dp)
                        .testTag("control_buttons_toggle")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = stringResource(
                                if (showPhysicalButtons) R.string.control_buttons_shown else R.string.control_buttons_hidden
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (showPhysicalButtons) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        } else if (!speedPanelExpanded) {
            val activeSensitivity = if (airMouseMode) airMouseSensitivity else trackpadSensitivity
            val summaryText = if (airMouseMode) {
                "${stringResource(R.string.control_mode_air_mouse)} · ${"%.1f".format(activeSensitivity)}x"
            } else {
                val layoutLabel = stringResource(mouseLayout.labelRes)
                "$layoutLabel · ${"%.1f".format(activeSensitivity)}x · ${localButtonLayout.label}"
            }
            Surface(
                onClick = onToggleSpeedPanel,
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("control_portrait_tune_summary")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = summaryText,
                        style = MonoTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Filled.SwapHoriz,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        AnimatedVisibility(visible = dragLocked) {
            Surface(
                onClick = {
                    effectiveSetMouseButton(BluetoothHidController.MOUSE_LEFT, false)
                    onDragLockedChange(false)
                    onLongPressHeldChange(false)
                    onUnlockDrag()
                },
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("control_drag_locked_release_banner")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.tune_drag_locked_banner),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        AnimatedVisibility(visible = speedPanelExpanded) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val activeSensitivity = if (airMouseMode) airMouseSensitivity else trackpadSensitivity
                    val speedPresets = listOf(0.6f, 1.0f, 1.4f, 1.8f, 2.4f, 3.0f)
                    SettingOptionChipStrip(
                        title = stringResource(
                            if (airMouseMode) R.string.control_speed_air else R.string.control_speed_pad,
                            "%.1f".format(activeSensitivity)
                        ),
                        options = speedPresets,
                        selected = speedPresets.minByOrNull { kotlin.math.abs(it - activeSensitivity) } ?: 1.4f,
                        labelOf = { "${"%.1f".format(it)}x" },
                        onSelect = { value ->
                            if (airMouseMode) {
                                onAirMouseSensitivityChange(value)
                            } else {
                                onTrackpadSensitivityChange(value)
                            }
                        },
                        testTagPrefix = "control_sensitivity"
                    )
                    if (!airMouseMode) {
                        val touchpadOptions = com.example.ui.components.MouseLayoutVariant.TOUCHPAD_OPTIONS
                        val currentTouchpadOpt = if (mouseLayout.isTouchpadOption) {
                            mouseLayout
                        } else {
                            com.example.ui.components.MouseLayoutVariant.TRACKPAD
                        }
                        val touchpadOptionLabels = touchpadOptions.associateWith { stringResource(it.labelRes) }
                        SettingOptionChipStrip(
                            title = stringResource(R.string.touchpad_mode_options_title),
                            options = touchpadOptions,
                            selected = currentTouchpadOpt,
                            labelOf = { touchpadOptionLabels[it].orEmpty() },
                            onSelect = onSelectMouseLayout,
                            testTagPrefix = "control_touchpad_option"
                        )
                    }
                    SettingOptionChipStrip(
                        title = stringResource(R.string.tune_accel_curve_title),
                        options = TrackpadAccelCurve.entries,
                        selected = settings.trackpadAccelCurve,
                        labelOf = { it.label },
                        onSelect = onSetTrackpadAccelCurve,
                        testTagPrefix = "control_tune_accel"
                    )
                    SettingOptionChipStrip(
                        title = stringResource(R.string.tune_volume_click_title),
                        options = VolumeKeyClickMode.entries,
                        selected = settings.volumeKeyClickMode,
                        labelOf = { it.label },
                        onSelect = onSetVolumeKeyClickMode,
                        testTagPrefix = "control_tune_vol_click"
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.tune_section_behavior),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            SettingToggleChip(
                                label = stringResource(R.string.control_natural_scroll),
                                selected = settings.naturalScroll,
                                onToggle = onSetNaturalScroll,
                                icon = Icons.Filled.SwapVert,
                                testTag = "control_natural_scroll_toggle"
                            )
                            if (!airMouseMode) {
                                FilterChip(
                                    selected = localButtonLayout != TouchpadButtonLayout.NONE,
                                    onClick = {
                                        val next = localButtonLayout.next()
                                        localButtonLayout = next
                                        onButtonLayoutChange(next)
                                    },
                                    label = {
                                        Text(
                                            text = localButtonLayout.label,
                                            style = MonoTextStyle,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("control_tune_buttons_toggle")
                                )
                                FilterChip(
                                    selected = modifierRailPos != TouchpadModifierRailPosition.OFF,
                                    onClick = { modifierRailPos = modifierRailPos.next() },
                                    label = {
                                        Text(
                                            text = modifierRailPos.label,
                                            style = MonoTextStyle,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("touchpad_mods_rail_chip")
                                )
                            }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.tune_section_quick_tools),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (!airMouseMode) {
                                FilterChip(
                                    selected = numpadVisible,
                                    onClick = { numpadVisible = !numpadVisible },
                                    label = {
                                        Text(
                                            text = stringResource(R.string.tune_numpad),
                                            style = MonoTextStyle,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("touchpad_numpad_chip")
                                )
                            }
                            FilterChip(
                                selected = dragLocked,
                                onClick = {
                                    if (dragLocked) {
                                        effectiveSetMouseButton(BluetoothHidController.MOUSE_LEFT, false)
                                        onDragLockedChange(false)
                                        onLongPressHeldChange(false)
                                        onUnlockDrag()
                                    } else {
                                        onDragLockedChange(true)
                                        onLongPressHeldChange(true)
                                        effectiveSetMouseButton(BluetoothHidController.MOUSE_LEFT, true)
                                    }
                                },
                                label = {
                                    Text(
                                        text = stringResource(
                                            if (dragLocked) R.string.tune_drag_on else R.string.tune_box_select
                                        ),
                                        style = MonoTextStyle,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("touchpad_box_select_chip")
                            )
                            FilterChip(
                                selected = false,
                                onClick = onOpenRadialMenu,
                                label = {
                                    Text(
                                        text = stringResource(R.string.tune_radial),
                                        style = MonoTextStyle,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("touchpad_radial_menu_chip")
                            )
                            if (airMouseMode) {
                                FilterChip(
                                    selected = true,
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onRecenterAirMouse()
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.CenterFocusStrong,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(R.string.control_recenter),
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("control_airmouse_recenter_btn")
                                )
                            }
                        }
                    }
                }
            }
        }

        if (airMouseMode) {
            val isLeftHeld = dragLocked || airMouseLeftHeld
            val accentColor = MaterialTheme.colorScheme.primary
            val holdColor = MaterialTheme.colorScheme.tertiary
            val padCenterColor = MaterialTheme.colorScheme.surfaceContainerHigh
            val padEdgeColor = MaterialTheme.colorScheme.surfaceContainerLow
            val dotGridColor = MaterialTheme.colorScheme.outlineVariant
            val hintTextColor = MaterialTheme.colorScheme.onSurfaceVariant
            // Air Mouse stage matched 1:1 with TrackpadSurface: rounded 22dp, 1.5dp border, radial gradient, 36dp dot grid
            Surface(
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(
                    width = 1.5.dp,
                    color = if (isLeftHeld) holdColor else accentColor.copy(alpha = 0.55f)
                ),
                color = padEdgeColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(22.dp))
                    .pointerInput(Unit) {
                        var lastTapMs = 0L
                        var lastTapPos = Offset.Zero
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val downPos = down.position
                            var prevPos = downPos
                            val downTime = android.os.SystemClock.uptimeMillis()
                            var maxTravel = 0f
                            var isDragging = false
                            var scrollAccum = 0f
                            var totalDy = 0f

                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                    ?: event.changes.firstOrNull()
                                    ?: break
                                val deltaY = change.position.y - prevPos.y
                                prevPos = change.position
                                val distFromDown = (change.position - downPos).getDistance()
                                if (distFromDown > maxTravel) maxTravel = distFromDown
                                if (maxTravel > 18f) isDragging = true

                                if (isDragging) {
                                    change.consume()
                                    totalDy += deltaY
                                    scrollAccum += deltaY
                                    val rawSteps = (scrollAccum / 28f).toInt()
                                    if (rawSteps != 0) {
                                        scrollAccum -= rawSteps * 28f
                                        val wheelSteps = if (latestNaturalScroll) -rawSteps else rawSteps
                                        val steps = wheelSteps.coerceIn(-6, 6)
                                        when (latestTransport) {
                                            ControlTransport.BLUETOOTH_HID -> latestOnHidMove(0, 0, steps)
                                            ControlTransport.REMOTE_DESKTOP -> latestOnDispatchRdInput(latestActiveRdMode, "Mouse wheel $steps")
                                            else -> latestOnScrcpyMove(0, 0, steps)
                                        }
                                    }
                                }

                                if (change.changedToUpIgnoreConsumed() || !change.pressed) {
                                    val now = android.os.SystemClock.uptimeMillis()
                                    val elapsed = now - downTime
                                    if (!isDragging && maxTravel <= 18f && elapsed <= 320L) {
                                        val isDoubleTap = lastTapMs > 0L &&
                                            (now - lastTapMs) <= 380L &&
                                            (downPos - lastTapPos).getDistance() <= 140f
                                        if (isDoubleTap) {
                                            lastTapMs = 0L
                                            lastTapPos = Offset.Zero
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            latestOnRecenterAirMouse()
                                        } else {
                                            lastTapMs = now
                                            lastTapPos = downPos
                                        }
                                    } else {
                                        lastTapMs = 0L
                                        lastTapPos = Offset.Zero
                                    }
                                    break
                                }
                            }
                        }
                    }
                    .testTag("control_air_mouse_surface")
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(padCenterColor, padEdgeColor)
                            )
                        )
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val step = 36.dp.toPx()
                        val dotColor = dotGridColor.copy(alpha = 0.72f)
                        var x = step
                        while (x < size.width) {
                            var y = step
                            while (y < size.height) {
                                drawCircle(color = dotColor, radius = 1.5.dp.toPx(), center = Offset(x, y))
                                y += step
                            }
                            x += step
                        }
                    }

                    // Active Drag / Recentered status badge at top center
                    androidx.compose.animation.AnimatedVisibility(
                        visible = isLeftHeld || showRecenteredBadge,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 12.dp)
                    ) {
                        val showingDrag = isLeftHeld
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (showingDrag) {
                                holdColor.copy(alpha = 0.18f)
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer
                            },
                            border = BorderStroke(
                                1.dp,
                                if (showingDrag) holdColor else MaterialTheme.colorScheme.secondary
                            )
                        ) {
                            Text(
                                text = stringResource(
                                    if (showingDrag) R.string.control_dragging_badge else R.string.control_recentered_badge
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (showingDrag) holdColor else MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 24.dp, vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Mouse,
                            contentDescription = null,
                            tint = if (isLeftHeld) holdColor else accentColor.copy(alpha = 0.75f),
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = stringResource(
                                if (isLeftHeld) R.string.airmouse_title_holding else R.string.airmouse_title_default
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            textAlign = TextAlign.Center,
                            color = if (isLeftHeld) holdColor else hintTextColor
                        )
                        Text(
                            text = stringResource(R.string.airmouse_tap_recenter_hint),
                            style = MaterialTheme.typography.labelSmall,
                            textAlign = TextAlign.Center,
                            color = hintTextColor.copy(alpha = 0.85f)
                        )
                    }

                    val volHint = when (settings.volumeKeyClickMode) {
                        VolumeKeyClickMode.UP_LEFT_DOWN_RIGHT -> stringResource(R.string.airmouse_vol_up_left_down_right)
                        VolumeKeyClickMode.UP_RIGHT_DOWN_LEFT -> stringResource(R.string.airmouse_vol_up_right_down_left)
                        VolumeKeyClickMode.OFF -> stringResource(R.string.airmouse_vol_off)
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Text(
                            text = volHint,
                            style = MonoTextStyle,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // Bottom buttons for Air Mouse matched 1:1 with Trackpad (52.dp height, 26.dp pill corners)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HoldableLeftClickButton(
                    isBluetoothHid = useRelativeMouse,
                    dragLocked = dragLocked,
                    isExternallyPressed = volumeLeftPressed,
                    isExternallyHeld = dragLocked || airMouseLeftHeld,
                    cornerRadiusDp = 26,
                    minHeightDp = 52,
                    testTagName = "air_mouse_left_click_btn",
                    onHeldChanged = onAirMouseLeftHeldChange,
                    onUnlockDrag = onUnlockDrag,
                    onHidClick = effectiveMouseClick,
                    onSetHidButton = effectiveSetMouseButton,
                    onAdbTap = onAdbTap,
                    modifier = Modifier.weight(1f)
                )
                CompactMiddleClickButton(
                    enabled = useRelativeMouse,
                    minHeightDp = 52,
                    cornerRadiusDp = 26,
                    testTagName = "air_mouse_middle_click_btn",
                    onClick = { effectiveMouseClick(BluetoothHidController.MOUSE_MIDDLE) }
                )
                HoldableRightClickButton(
                    isBluetoothHid = useRelativeMouse,
                    isExternallyPressed = volumeRightPressed,
                    cornerRadiusDp = 26,
                    minHeightDp = 52,
                    testTagName = "air_mouse_right_click_btn",
                    onHidClick = effectiveMouseClick,
                    onSetHidButton = effectiveSetMouseButton,
                    onFallbackTap = { effectiveMouseClick(BluetoothHidController.MOUSE_RIGHT) },
                    modifier = Modifier.weight(1f)
                )
            }
        } else if (mouseLayout == com.example.ui.components.MouseLayoutVariant.DRAWING_TABLET) {
            DrawingTabletDeck(
                transport = transport,
                activeRdMode = activeRdMode,
                sensitivity = effectiveTrackpadSensitivity,
                effectiveMouseMove = effectiveMouseMove,
                effectiveMouseClick = effectiveMouseClick,
                effectiveSetMouseButton = effectiveSetMouseButton,
                onAdbTap = onAdbTap,
                onAdbSwipe = onAdbSwipe,
                onSendKey = { hidUsage, adbKey, mods ->
                    when (transport) {
                        ControlTransport.BLUETOOTH_HID -> {
                            if (mods != 0.toByte()) onHidKeyTap(hidUsage, mods)
                            else onSendKeyWithStickyMods(hidUsage, adbKey)
                        }
                        ControlTransport.REMOTE_DESKTOP -> onDispatchRdInput(
                            activeRdMode,
                            "Key usage=${hidUsage.toInt() and 0xFF} mod=${mods.toInt() and 0xFF}"
                        )
                        else -> if (adbKey != null) onAdbKey(adbKey)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        } else if (mouseLayout == com.example.ui.components.MouseLayoutVariant.CAD_3D) {
            CadViewportNavDeck(
                sensitivity = effectiveTrackpadSensitivity,
                effectiveMouseMove = effectiveMouseMove,
                effectiveSetMouseButton = effectiveSetMouseButton,
                onSendKey = { hidUsage, adbKey, mods ->
                    when (transport) {
                        ControlTransport.BLUETOOTH_HID -> {
                            if (mods != 0.toByte()) onHidKeyTap(hidUsage, mods)
                            else onSendKeyWithStickyMods(hidUsage, adbKey)
                        }
                        ControlTransport.REMOTE_DESKTOP -> onDispatchRdInput(
                            activeRdMode,
                            "Key usage=${hidUsage.toInt() and 0xFF} mod=${mods.toInt() and 0xFF}"
                        )
                        else -> if (adbKey != null) onAdbKey(adbKey)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        } else {
            // Pinned Full-Weight Trackpad Surface with optional edge-docked sticky modifier rail & Numpad overlay
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (modifierRailPos == TouchpadModifierRailPosition.LEFT) {
                    TouchpadStickyModifierRail(
                        ctrlHeld = ctrlHeld,
                        altHeld = altHeld,
                        shiftHeld = shiftHeld,
                        metaHeld = metaHeld,
                        onToggleCtrl = onToggleCtrl,
                        onToggleAlt = onToggleAlt,
                        onToggleShift = onToggleShift,
                        onToggleMeta = onToggleMeta
                    )
                }
                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    TrackpadSurface(
                        isBluetoothHid = useRelativeMouse,
                        sensitivity = effectiveTrackpadSensitivity,
                        naturalScroll = settings.naturalScroll,
                        dragLocked = dragLocked || longPressHeld || touchpadLeftHeld,
                        amoledBlack = false,
                        accelCurve = settings.trackpadAccelCurve,
                        modifier = Modifier.fillMaxSize(),
                        onHidMove = effectiveMouseMove,
                        onHidClick = effectiveMouseClick,
                        onPinchZoom = effectiveZoomWheel,
                        onSetHidButton = { bit, pressed ->
                            if (bit == BluetoothHidController.MOUSE_LEFT) {
                                onLongPressHeldChange(pressed)
                            }
                            effectiveSetMouseButton(bit, pressed)
                        },
                        onAdbTap = onAdbTap,
                        onAdbSwipe = onAdbSwipe
                    )
                    if (numpadVisible) {
                        TouchpadNumpadOverlay(
                            onSendKey = { hidUsage, adbKey -> onSendKeyWithStickyMods(hidUsage, adbKey) },
                            onClose = { numpadVisible = false },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                if (modifierRailPos == TouchpadModifierRailPosition.RIGHT) {
                    TouchpadStickyModifierRail(
                        ctrlHeld = ctrlHeld,
                        altHeld = altHeld,
                        shiftHeld = shiftHeld,
                        metaHeld = metaHeld,
                        onToggleCtrl = onToggleCtrl,
                        onToggleAlt = onToggleAlt,
                        onToggleShift = onToggleShift,
                        onToggleMeta = onToggleMeta
                    )
                }
            }

            // Optional Presenter controls strip for MouseLayoutVariant.PRESENTER
            if (mouseLayout == com.example.ui.components.MouseLayoutVariant.PRESENTER) {
                MousePresenterBar(
                    onPrevSlide = { onSendKeyWithStickyMods(com.example.core.hid.HidKeyMap.KEY_PAGE_UP, 92) },
                    onNextSlide = { onSendKeyWithStickyMods(com.example.core.hid.HidKeyMap.KEY_PAGE_DOWN, 93) },
                    onBlackScreen = { onSendKeyWithStickyMods(0x05, 30) },
                    onClickOk = { effectiveMouseClick(BluetoothHidController.MOUSE_LEFT) }
                )
            }

            // Pinned Bottom Physical Mouse Buttons (0 = clickpad, 2 = L+R, 3 = L+M+R; swapped for Left-Hand)
            if (buttonLayout != TouchpadButtonLayout.NONE) {
                val leftHanded = mouseLayout == com.example.ui.components.MouseLayoutVariant.LEFT_HAND
                val primaryButton: @Composable (Modifier) -> Unit = { btnMod ->
                    HoldableLeftClickButton(
                        isBluetoothHid = useRelativeMouse,
                        dragLocked = dragLocked || longPressHeld,
                        isExternallyPressed = false,
                        isExternallyHeld = dragLocked || longPressHeld || touchpadLeftHeld,
                        cornerRadiusDp = 26,
                        minHeightDp = 52,
                        testTagName = "control_left_click_btn",
                        onHeldChanged = onTouchpadLeftHeldChange,
                        onUnlockDrag = {
                            onUnlockDrag()
                            onLongPressHeldChange(false)
                        },
                        onHidClick = effectiveMouseClick,
                        onSetHidButton = effectiveSetMouseButton,
                        onAdbTap = onAdbTap,
                        modifier = btnMod
                    )
                }
                val secondaryButton: @Composable (Modifier) -> Unit = { btnMod ->
                    HoldableRightClickButton(
                        isBluetoothHid = useRelativeMouse,
                        cornerRadiusDp = 26,
                        minHeightDp = 52,
                        testTagName = "control_right_click_btn",
                        onHidClick = effectiveMouseClick,
                        onSetHidButton = effectiveSetMouseButton,
                        onFallbackTap = { effectiveMouseClick(BluetoothHidController.MOUSE_RIGHT) },
                        modifier = btnMod
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (leftHanded) secondaryButton(Modifier.weight(1f)) else primaryButton(Modifier.weight(1f))
                    if (buttonLayout == TouchpadButtonLayout.THREE) {
                        CompactMiddleClickButton(
                            enabled = useRelativeMouse,
                            minHeightDp = 52,
                            cornerRadiusDp = 26,
                            testTagName = "control_middle_click_btn",
                            onClick = { effectiveMouseClick(BluetoothHidController.MOUSE_MIDDLE) }
                        )
                    }
                    if (leftHanded) primaryButton(Modifier.weight(1f)) else secondaryButton(Modifier.weight(1f))
                }
            }
        }
    }
}
