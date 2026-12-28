package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.hid.BluetoothHidController
import com.example.core.hid.HidKeyMap
import com.example.core.model.MediaRemoteMacro
import com.example.core.model.RemoteMode
import com.example.ui.theme.MonoTextStyle
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class CadDragMode(val label: String) {
    ORBIT("Orbit"),
    PAN("Pan"),
    ZOOM("Zoom")
}

private enum class JogWheelMode(val label: String) {
    FRAME("Frame"),
    SCROLL("Scroll"),
    VOLUME("Volume"),
    SHUTTLE("J / K / L")
}

private data class DeckShortcutTile(
    val id: String,
    val label: String,
    val subLabel: String,
    val usage: Byte,
    val mods: Byte = 0,
    val adbKey: Int,
    val emphasized: Boolean = false
)

@Composable
private fun StudioKeyChip(
    label: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MonoTextStyle,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        },
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(tag)
    )
}

/**
 * Drawing Tablet / Pen Pad deck with live normalized coordinates, pressure telemetry,
 * stroke preview trail, brush/undo controls, and side buttons.
 */
@Composable
internal fun DrawingTabletDeck(
    transport: ControlTransport,
    activeRdMode: RemoteMode,
    sensitivity: Float,
    effectiveMouseMove: (Int, Int, Int) -> Unit,
    effectiveMouseClick: (Int) -> Unit,
    effectiveSetMouseButton: (Int, Boolean) -> Unit,
    onAdbTap: (Float, Float) -> Unit,
    onAdbSwipe: (Float, Float, Float, Float) -> Unit,
    onSendKey: (hidUsage: Byte, adbKey: Int?, mods: Byte) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var activeStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var normX by remember { mutableFloatStateOf(0.5f) }
    var normY by remember { mutableFloatStateOf(0.5f) }
    var pressure by remember { mutableFloatStateOf(0f) }
    var eraserMode by remember { mutableStateOf(false) }
    var penDown by remember { mutableStateOf(false) }

    val latestMove by rememberUpdatedState(effectiveMouseMove)
    val latestSetBtn by rememberUpdatedState(effectiveSetMouseButton)
    val latestAdbTap by rememberUpdatedState(onAdbTap)
    val latestAdbSwipe by rememberUpdatedState(onAdbSwipe)
    val latestSensitivity by rememberUpdatedState(sensitivity)
    val latestTransport by rememberUpdatedState(transport)

    DisposableEffect(Unit) {
        onDispose {
            if (penDown) {
                penDown = false
                latestSetBtn(BluetoothHidController.MOUSE_LEFT, false)
            }
        }
    }

    val accent = if (eraserMode) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
    val bgCenter = MaterialTheme.colorScheme.surfaceContainerHigh
    val bgEdge = MaterialTheme.colorScheme.surfaceContainerLow
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val crosshairColor = accent.copy(alpha = 0.55f)

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("drawing_tablet_deck"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StudioKeyChip(
                label = if (eraserMode) "Eraser ON" else "Pen",
                selected = eraserMode,
                tag = "tablet_eraser_chip",
                onClick = {
                    eraserMode = !eraserMode
                    onSendKey(if (eraserMode) 0x08 else 0x05, if (eraserMode) 33 else 30, 0)
                }
            )
            StudioKeyChip("Size -", false, "tablet_brush_down", { onSendKey(0x2F, 71, 0) })
            StudioKeyChip("Size +", false, "tablet_brush_up", { onSendKey(0x30, 72, 0) })
            StudioKeyChip("Undo", false, "tablet_undo", { onSendKey(0x1D, 54, BluetoothHidController.MOD_CTRL) })
            StudioKeyChip("Redo", false, "tablet_redo", {
                onSendKey(0x1D, 54, (BluetoothHidController.MOD_CTRL.toInt() or BluetoothHidController.MOD_SHIFT.toInt()).toByte())
            })
            StudioKeyChip("Clear", false, "tablet_clear_canvas", {
                strokes.clear()
                activeStroke = emptyList()
            })
        }

        Surface(
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.5.dp, if (penDown) accent else gridColor),
            color = bgEdge,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(22.dp))
                .testTag("drawing_tablet_surface")
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val w = size.width.coerceAtLeast(1)
                        val h = size.height.coerceAtLeast(1)
                        var prev = down.position
                        val startNorm = Offset(
                            (down.position.x / w).coerceIn(0f, 1f),
                            (down.position.y / h).coerceIn(0f, 1f)
                        )
                        normX = startNorm.x
                        normY = startNorm.y
                        pressure = down.pressure.coerceIn(0f, 1f)
                        activeStroke = listOf(startNorm)
                        penDown = true
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (latestTransport != ControlTransport.SCRCPY) {
                            latestSetBtn(BluetoothHidController.MOUSE_LEFT, true)
                        }
                        var accumX = 0f
                        var accumY = 0f
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                                ?: break
                            val curNorm = Offset(
                                (change.position.x / w).coerceIn(0f, 1f),
                                (change.position.y / h).coerceIn(0f, 1f)
                            )
                            normX = curNorm.x
                            normY = curNorm.y
                            pressure = change.pressure.coerceIn(0f, 1f)
                            val delta = change.position - prev
                            prev = change.position
                            if (delta.getDistance() > 2f) {
                                change.consume()
                                activeStroke = (activeStroke + curNorm).takeLast(120)
                                if (latestTransport != ControlTransport.SCRCPY) {
                                    accumX += delta.x * latestSensitivity * 0.8f
                                    accumY += delta.y * latestSensitivity * 0.8f
                                    val dx = accumX.toInt()
                                    val dy = accumY.toInt()
                                    if (dx != 0 || dy != 0) {
                                        accumX -= dx
                                        accumY -= dy
                                        latestMove(dx, dy, 0)
                                    }
                                }
                            }
                            if (!change.pressed) {
                                val finished = activeStroke
                                if (finished.size >= 2) {
                                    strokes.add(finished)
                                    if (strokes.size > 24) strokes.removeAt(0)
                                }
                                if (latestTransport == ControlTransport.SCRCPY) {
                                    if (finished.size >= 2) {
                                        latestAdbSwipe(startNorm.x, startNorm.y, curNorm.x, curNorm.y)
                                    } else {
                                        latestAdbTap(startNorm.x, startNorm.y)
                                    }
                                } else {
                                    latestSetBtn(BluetoothHidController.MOUSE_LEFT, false)
                                }
                                activeStroke = emptyList()
                                penDown = false
                                pressure = 0f
                                break
                            }
                        }
                    }
                }
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(bgCenter, bgEdge),
                            center = Offset(size.width / 2f, size.height / 2f),
                            radius = size.maxDimension * 0.72f
                        )
                    )
                    val cols = 8
                    val rows = 6
                    for (c in 1 until cols) {
                        val x = size.width * c / cols
                        drawLine(gridColor.copy(alpha = 0.25f), Offset(x, 0f), Offset(x, size.height), 1f)
                    }
                    for (r in 1 until rows) {
                        val y = size.height * r / rows
                        drawLine(gridColor.copy(alpha = 0.25f), Offset(0f, y), Offset(size.width, y), 1f)
                    }
                    fun drawNormalizedStroke(pts: List<Offset>, alpha: Float) {
                        if (pts.size < 2) return
                        val path = Path().apply {
                            moveTo(pts.first().x * size.width, pts.first().y * size.height)
                            for (i in 1 until pts.size) {
                                lineTo(pts[i].x * size.width, pts[i].y * size.height)
                            }
                        }
                        drawPath(
                            path = path,
                            color = accent.copy(alpha = alpha),
                            style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
                    strokes.forEach { drawNormalizedStroke(it, 0.35f) }
                    drawNormalizedStroke(activeStroke, 0.92f)

                    val cx = normX * size.width
                    val cy = normY * size.height
                    drawLine(crosshairColor, Offset(cx, 0f), Offset(cx, size.height), 1.5f)
                    drawLine(crosshairColor, Offset(0f, cy), Offset(size.width, cy), 1.5f)
                    drawCircle(
                        color = accent,
                        radius = (8f + pressure * 18f),
                        center = Offset(cx, cy),
                        style = Stroke(width = 2.5f)
                    )
                }
                Text(
                    text = "X %.2f  Y %.2f  P %d%%  ·  %s".format(
                        normX,
                        normY,
                        (pressure * 100).roundToInt(),
                        if (transport == ControlTransport.REMOTE_DESKTOP) activeRdMode.shortLabel else transport.shortCode
                    ),
                    style = MonoTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                Triple("Left", BluetoothHidController.MOUSE_LEFT, "tablet_btn_left"),
                Triple("Mid", BluetoothHidController.MOUSE_MIDDLE, "tablet_btn_mid"),
                Triple("Right", BluetoothHidController.MOUSE_RIGHT, "tablet_btn_right")
            ).forEach { (label, bit, tag) ->
                Surface(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        effectiveMouseClick(bit)
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag(tag)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

/**
 * CAD / 3D Viewport Navigation deck (Orbit, Pan, Zoom drag pad + numpad view presets).
 */
@Composable
internal fun CadViewportNavDeck(
    sensitivity: Float,
    effectiveMouseMove: (Int, Int, Int) -> Unit,
    effectiveSetMouseButton: (Int, Boolean) -> Unit,
    onSendKey: (hidUsage: Byte, adbKey: Int?, mods: Byte) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    var dragMode by remember { mutableStateOf(CadDragMode.ORBIT) }
    var dragging by remember { mutableStateOf(false) }

    val latestMode by rememberUpdatedState(dragMode)
    val latestSens by rememberUpdatedState(sensitivity)
    val latestMove by rememberUpdatedState(effectiveMouseMove)
    val latestSetBtn by rememberUpdatedState(effectiveSetMouseButton)
    val latestKey by rememberUpdatedState(onSendKey)

    DisposableEffect(Unit) {
        onDispose {
            if (dragging) {
                dragging = false
                latestSetBtn(BluetoothHidController.MOUSE_MIDDLE, false)
            }
        }
    }

    val accent = MaterialTheme.colorScheme.primary
    val bgCenter = MaterialTheme.colorScheme.surfaceContainerHigh
    val bgEdge = MaterialTheme.colorScheme.surfaceContainerLow
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("cad_viewport_deck"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CadDragMode.entries.forEach { mode ->
                StudioKeyChip(
                    label = mode.label,
                    selected = dragMode == mode,
                    tag = "cad_mode_${mode.name.lowercase()}",
                    onClick = { dragMode = mode },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.5.dp, if (dragging) accent else gridColor),
            color = bgEdge,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(22.dp))
                .testTag("cad_viewport_surface")
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var prev = down.position
                        var accumX = 0f
                        var accumY = 0f
                        var accumWheel = 0f
                        val startMode = latestMode
                        dragging = true
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (startMode == CadDragMode.ORBIT || startMode == CadDragMode.PAN) {
                            if (startMode == CadDragMode.PAN) {
                                latestKey(0xE1.toByte(), 59, BluetoothHidController.MOD_SHIFT)
                            }
                            latestSetBtn(BluetoothHidController.MOUSE_MIDDLE, true)
                        }
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                                ?: break
                            val delta = change.position - prev
                            prev = change.position
                            if (delta.getDistance() > 1.5f) {
                                change.consume()
                                if (startMode == CadDragMode.ZOOM) {
                                    accumWheel += -delta.y
                                    val steps = (accumWheel / 28f).toInt()
                                    if (steps != 0) {
                                        accumWheel -= steps * 28f
                                        latestMove(0, 0, steps.coerceIn(-6, 6))
                                    }
                                } else {
                                    accumX += delta.x * latestSens
                                    accumY += delta.y * latestSens
                                    val dx = accumX.toInt()
                                    val dy = accumY.toInt()
                                    if (dx != 0 || dy != 0) {
                                        accumX -= dx
                                        accumY -= dy
                                        latestMove(dx, dy, 0)
                                    }
                                }
                            }
                            if (!change.pressed) {
                                if (startMode == CadDragMode.ORBIT || startMode == CadDragMode.PAN) {
                                    latestSetBtn(BluetoothHidController.MOUSE_MIDDLE, false)
                                }
                                dragging = false
                                break
                            }
                        }
                    }
                }
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(bgCenter, bgEdge),
                            center = Offset(size.width / 2f, size.height / 2f),
                            radius = size.maxDimension * 0.72f
                        )
                    )
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val r = minOf(size.width, size.height) * 0.28f
                    drawCircle(gridColor.copy(alpha = 0.45f), r, Offset(cx, cy), style = Stroke(2f))
                    drawLine(accent.copy(alpha = 0.65f), Offset(cx - r * 1.2f, cy), Offset(cx + r * 1.2f, cy), 2f)
                    drawLine(accent.copy(alpha = 0.65f), Offset(cx, cy - r * 1.2f), Offset(cx, cy + r * 1.2f), 2f)
                }
                Text(
                    text = "${dragMode.label.uppercase()} DRAG PAD",
                    style = MonoTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        val presets = listOf(
            listOf(
                Triple("Front 1", 0x59.toByte(), 145),
                Triple("Right 3", 0x5B.toByte(), 147),
                Triple("Top 7", 0x5F.toByte(), 151)
            ),
            listOf(
                Triple("Iso 0", 0x62.toByte(), 144),
                Triple("Ortho 5", 0x5D.toByte(), 149),
                Triple("Frame .", 0x63.toByte(), 158)
            )
        )
        presets.forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { (label, usage, adb) ->
                    Surface(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSendKey(usage, adb, 0)
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("cad_view_${label.lowercase().replace(' ', '_').replace('.', 'd')}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(label, style = MonoTextStyle, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StudioKeyChip("Home", false, "cad_home", { onSendKey(0x4A, 122, 0) }, Modifier.weight(1f))
            StudioKeyChip("Wire Z", false, "cad_wire", { onSendKey(0x1D, 54, 0) }, Modifier.weight(1f))
            StudioKeyChip("Undo", false, "cad_undo", { onSendKey(0x1D, 54, BluetoothHidController.MOD_CTRL) }, Modifier.weight(1f))
        }
    }
}

/**
 * Stream Deck / Macro Grid with System, Dev/Edit, and custom user macro pages.
 */
@Composable
internal fun StreamDeckMacroGrid(
    macros: List<MediaRemoteMacro>,
    isBluetoothHid: Boolean,
    onSendKey: (hidUsage: Byte?, hidMods: Byte, adbKey: Int?) -> Unit,
    onExecuteMacro: (MediaRemoteMacro, Boolean) -> Unit,
    onOpenMacrosDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    var page by remember { mutableIntStateOf(0) }
    val ctrl = BluetoothHidController.MOD_CTRL
    val shift = BluetoothHidController.MOD_SHIFT
    val alt = BluetoothHidController.MOD_ALT
    val meta = BluetoothHidController.MOD_META
    val ctrlShift = (ctrl.toInt() or shift.toInt()).toByte()

    val systemTiles = remember {
        listOf(
            DeckShortcutTile("copy", "Copy", "Ctrl+C", 0x06, ctrl, 278, emphasized = true),
            DeckShortcutTile("paste", "Paste", "Ctrl+V", 0x19, ctrl, 279, emphasized = true),
            DeckShortcutTile("undo", "Undo", "Ctrl+Z", 0x1D, ctrl, 54),
            DeckShortcutTile("redo", "Redo", "Ctrl+Y", 0x1C, ctrl, 53),
            DeckShortcutTile("find", "Find", "Ctrl+F", 0x09, ctrl, 34),
            DeckShortcutTile("save", "Save", "Ctrl+S", 0x16, ctrl, 47),
            DeckShortcutTile("alttab", "Switch", "Alt+Tab", HidKeyMap.KEY_TAB, alt, 61),
            DeckShortcutTile("desk", "Desktop", "Win+D", 0x07, meta, 32),
            DeckShortcutTile("taskmgr", "TaskMgr", "Ctrl+Sh+Esc", HidKeyMap.KEY_ESC, ctrlShift, 111),
            DeckShortcutTile("shot", "Screen", "PrtSc", 0x46, 0, 120),
            DeckShortcutTile("lock", "Lock", "Win+L", 0x0F, meta, 40),
            DeckShortcutTile("esc", "Esc", "Esc", HidKeyMap.KEY_ESC, 0, 111)
        )
    }
    val devTiles = remember {
        listOf(
            DeckShortcutTile("term", "Terminal", "Ctrl+`", 0x35, ctrl, 68, emphasized = true),
            DeckShortcutTile("cmd", "Palette", "Ctrl+Sh+P", 0x13, ctrlShift, 44, emphasized = true),
            DeckShortcutTile("cmt", "Comment", "Ctrl+/", 0x38, ctrl, 76),
            DeckShortcutTile("fmt", "Format", "Sh+Alt+F", 0x09, (shift.toInt() or alt.toInt()).toByte(), 34),
            DeckShortcutTile("prevtab", "Prev Tab", "Ctrl+PgUp", HidKeyMap.KEY_PAGE_UP, ctrl, 92),
            DeckShortcutTile("nexttab", "Next Tab", "Ctrl+PgDn", HidKeyMap.KEY_PAGE_DOWN, ctrl, 93),
            DeckShortcutTile("closetab", "Close", "Ctrl+W", 0x1A, ctrl, 51),
            DeckShortcutTile("reopen", "Reopen", "Ctrl+Sh+T", 0x17, ctrlShift, 48),
            DeckShortcutTile("zin", "Zoom +", "Ctrl+=", 0x2E, ctrl, 70),
            DeckShortcutTile("zout", "Zoom -", "Ctrl+-", 0x2D, ctrl, 69),
            DeckShortcutTile("full", "Fullscr", "F11", 0x44, 0, 141),
            DeckShortcutTile("run", "Run", "F5", 0x3E, 0, 135)
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("stream_deck_macro_grid"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StudioKeyChip("System", page == 0, "deck_page_system", { page = 0 }, Modifier.weight(1f))
            StudioKeyChip("Dev", page == 1, "deck_page_dev", { page = 1 }, Modifier.weight(1f))
            StudioKeyChip("Macros", page == 2, "deck_page_macros", { page = 2 }, Modifier.weight(1f))
        }

        if (page == 2) {
            if (macros.isEmpty()) {
                Surface(
                    onClick = onOpenMacrosDialog,
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth().weight(1f).testTag("deck_add_macro_empty")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(16.dp)) {
                        Text("No custom macros yet. Tap to add shortcuts.", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            } else {
                val rows = macros.take(12).chunked(3)
                rows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { macro ->
                            Surface(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onExecuteMacro(macro, isBluetoothHid)
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .heightIn(min = 48.dp)
                                    .testTag("deck_macro_${macro.id}")
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(6.dp)
                                ) {
                                    Text(
                                        text = macro.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        repeat(3 - rowItems.size) { Box(Modifier.weight(1f)) }
                    }
                }
            }
            StudioKeyChip("Edit Macros", false, "deck_edit_macros_btn", onOpenMacrosDialog, Modifier.fillMaxWidth())
        } else {
            val tiles = if (page == 0) systemTiles else devTiles
            tiles.chunked(3).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowItems.forEach { tile ->
                        Surface(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSendKey(tile.usage, tile.mods, tile.adbKey)
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = if (tile.emphasized) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(
                                width = if (tile.emphasized) 1.5.dp else 1.dp,
                                color = if (tile.emphasized) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .heightIn(min = 48.dp)
                                .testTag("deck_tile_${tile.id}")
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(4.dp)
                            ) {
                                Text(
                                    text = tile.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (tile.emphasized) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = tile.subLabel,
                                    style = MonoTextStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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

/**
 * Video/Audio Scrub & Jog Wheel deck with rotary dial haptics and editor transport controls.
 */
@Composable
internal fun MediaJogWheelDeck(
    transport: ControlTransport,
    activeRdMode: RemoteMode,
    onHidConsumerKey: (Int) -> Unit,
    onHidKeyTap: (Byte, Byte) -> Unit,
    onHidMouseMove: (Int, Int, Int) -> Unit,
    onDispatchRemoteDesktopInput: (RemoteMode, String) -> Unit,
    onAdbKey: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    var wheelMode by remember { mutableStateOf(JogWheelMode.FRAME) }
    var angleRad by remember { mutableFloatStateOf(0f) }

    val sendKey: (Byte, Int, Byte) -> Unit = { usage, adb, mods ->
        when (transport) {
            ControlTransport.BLUETOOTH_HID -> onHidKeyTap(usage, mods)
            ControlTransport.REMOTE_DESKTOP -> onDispatchRemoteDesktopInput(
                activeRdMode,
                "Key usage=${usage.toInt() and 0xFF} mod=${mods.toInt() and 0xFF}"
            )
            else -> onAdbKey(adb)
        }
    }
    val sendConsumer: (Int, Int, String) -> Unit = { usage, adb, rdName ->
        when (transport) {
            ControlTransport.BLUETOOTH_HID -> onHidConsumerKey(usage)
            ControlTransport.REMOTE_DESKTOP -> onDispatchRemoteDesktopInput(activeRdMode, rdName)
            else -> onAdbKey(adb)
        }
    }
    val emitStep: (Int) -> Unit = { dir ->
        when (wheelMode) {
            JogWheelMode.FRAME -> if (dir > 0) sendKey(HidKeyMap.KEY_RIGHT, 22, 0) else sendKey(HidKeyMap.KEY_LEFT, 21, 0)
            JogWheelMode.SCROLL -> when (transport) {
                ControlTransport.REMOTE_DESKTOP -> onDispatchRemoteDesktopInput(activeRdMode, "Mouse wheel ${-dir}")
                else -> onHidMouseMove(0, 0, -dir)
            }
            JogWheelMode.VOLUME -> if (dir > 0) {
                sendConsumer(BluetoothHidController.CONSUMER_VOL_UP, 24, "Media VolUp")
            } else {
                sendConsumer(BluetoothHidController.CONSUMER_VOL_DOWN, 25, "Media VolDown")
            }
            JogWheelMode.SHUTTLE -> if (dir > 0) sendKey(0x0F, 40, 0) else sendKey(0x0D, 38, 0) // L / J
        }
    }

    val latestEmit by rememberUpdatedState(emitStep)
    val accent = MaterialTheme.colorScheme.primary
    val ringColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val tickColor = MaterialTheme.colorScheme.outlineVariant

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("media_jog_wheel_deck"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            JogWheelMode.entries.forEach { mode ->
                StudioKeyChip(
                    label = mode.label,
                    selected = wheelMode == mode,
                    tag = "jog_mode_${mode.name.lowercase()}",
                    onClick = { wheelMode = mode }
                )
            }
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = ringColor,
                border = BorderStroke(1.5.dp, accent.copy(alpha = 0.5f)),
                modifier = Modifier
                    .size(236.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .testTag("media_jog_dial")
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            var prevAngle = atan2(down.position.y - cy, down.position.x - cx)
                            var accumAngle = 0f
                            val detentRad = (PI / 10.0).toFloat()
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                    ?: event.changes.firstOrNull()
                                    ?: break
                                val curAngle = atan2(change.position.y - cy, change.position.x - cx)
                                var delta = curAngle - prevAngle
                                if (delta > PI.toFloat()) delta -= (2f * PI.toFloat())
                                if (delta < -PI.toFloat()) delta += (2f * PI.toFloat())
                                prevAngle = curAngle
                                angleRad += delta
                                accumAngle += delta
                                change.consume()
                                while (accumAngle >= detentRad) {
                                    accumAngle -= detentRad
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    latestEmit(1)
                                }
                                while (accumAngle <= -detentRad) {
                                    accumAngle += detentRad
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    latestEmit(-1)
                                }
                                if (!change.pressed) break
                            }
                        }
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val outerR = size.minDimension * 0.44f
                        val innerR = outerR - 14f
                        for (i in 0 until 24) {
                            val a = angleRad + (i * (2f * PI.toFloat() / 24f))
                            drawLine(
                                color = if (i % 6 == 0) accent else tickColor,
                                start = Offset(cx + cos(a) * innerR, cy + sin(a) * innerR),
                                end = Offset(cx + cos(a) * outerR, cy + sin(a) * outerR),
                                strokeWidth = if (i % 6 == 0) 4f else 2f,
                                cap = StrokeCap.Round
                            )
                        }
                        val thumbR = size.minDimension * 0.28f
                        drawCircle(
                            color = accent,
                            radius = 12f,
                            center = Offset(cx + cos(angleRad) * thumbR, cy + sin(angleRad) * thumbR)
                        )
                    }
                    Surface(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (wheelMode == JogWheelMode.SHUTTLE) {
                                sendKey(0x0E, 39, 0) // K stop
                            } else {
                                sendConsumer(BluetoothHidController.CONSUMER_PLAY_PAUSE, 85, "Media PlayPause")
                            }
                        },
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, accent),
                        modifier = Modifier.size(72.dp).testTag("jog_center_play_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = "Play or pause",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StudioKeyChip("In (I)", false, "jog_mark_in", { sendKey(0x0C, 37, 0) }, Modifier.weight(1f))
            StudioKeyChip("Out (O)", false, "jog_mark_out", { sendKey(0x12, 43, 0) }, Modifier.weight(1f))
            StudioKeyChip("Split", false, "jog_split", { sendKey(0x05, 30, BluetoothHidController.MOD_CTRL) }, Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StudioKeyChip("Undo", false, "jog_undo", { sendKey(0x1D, 54, BluetoothHidController.MOD_CTRL) }, Modifier.weight(1f))
            StudioKeyChip("Fit", false, "jog_fit", { sendKey(0x1D, 54, BluetoothHidController.MOD_SHIFT) }, Modifier.weight(1f))
            StudioKeyChip("Play", false, "jog_play", {
                sendConsumer(BluetoothHidController.CONSUMER_PLAY_PAUSE, 85, "Media PlayPause")
            }, Modifier.weight(1f))
        }
    }
}
