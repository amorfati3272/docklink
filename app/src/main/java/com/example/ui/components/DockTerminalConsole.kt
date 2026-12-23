package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.model.AdbConnectionState
import com.example.core.terminal.DockTerminalContext
import com.example.ui.icons.automirrored.filled.OpenInNew
import com.example.ui.icons.filled.FolderOpen
import com.example.ui.icons.filled.Terminal
import com.example.ui.theme.MonoTextStyle

private fun quickChipsForContext(
    context: DockTerminalContext,
    isAdbConnected: Boolean
): List<Pair<String, String>> = when (context) {
    DockTerminalContext.DOCK -> buildList {
        add("devices" to "devices")
        add("pkg list" to "pkg list")
        add("status" to "status")
        add("reset-display" to "reset-display")
        if (isAdbConnected) {
            add("wm size" to "wm size")
            add("battery" to "dumpsys battery | grep level")
        }
        add("open bt" to "open bt")
        add("help" to "help")
    }
    DockTerminalContext.STREAM -> listOf(
        "stream status" to "stream status",
        "start" to "stream start",
        "stop" to "stream stop",
        "60 fps" to "stream fps 60",
        "pkg list" to "pkg list",
        "open moonlight" to "open moonlight",
        "open steam" to "open steam",
        "help" to "help"
    )
    DockTerminalContext.CONTROL -> listOf(
        "hid status" to "hid status",
        "open bt" to "open bt",
        "home" to "key home",
        "back" to "key back",
        "play/pause" to "media play",
        "vol+" to "key volup",
        "vol-" to "key voldown",
        "release" to "hid release",
        "help" to "help"
    )
    DockTerminalContext.LINK -> buildList {
        add("link status" to "link status")
        add("refresh" to "link refresh")
        add("open settings" to "open settings")
        add("play/pause" to "media play")
        add("find" to "find")
        if (isAdbConnected) {
            add("wm size" to "wm size")
            add("battery" to "dumpsys battery | grep level")
            add("apps" to "pm list packages -3")
        }
        add("help" to "help")
    }
}

@Composable
private fun accentForContext(context: DockTerminalContext): Color = when (context) {
    DockTerminalContext.DOCK -> MaterialTheme.colorScheme.tertiary
    DockTerminalContext.STREAM -> MaterialTheme.colorScheme.primary
    DockTerminalContext.CONTROL -> MaterialTheme.colorScheme.secondary
    DockTerminalContext.LINK -> MaterialTheme.colorScheme.primary
}

/**
 * Reusable context-aware DockLink Terminal surface shared across Dock, Stream, Control, and Link.
 * Tailors its prompt, quick-action chips, and placeholder to the active [terminalContext].
 */
@Composable
fun DockTerminalConsoleBody(
    adbState: AdbConnectionState,
    connectedEndpoint: String?,
    terminalLines: List<String>,
    termuxInstalled: Boolean,
    onRunCommand: (String) -> Unit,
    onOpenTermux: () -> Unit,
    modifier: Modifier = Modifier,
    terminalContext: DockTerminalContext = DockTerminalContext.DOCK,
    compact: Boolean = false,
    prefillRunCommand: String? = null,
    onPickApkForTarget: (() -> Unit)? = null,
    testTagPrefix: String = "dock_terminal"
) {
    val isAdbConnected = adbState == AdbConnectionState.CONNECTED
    var input by rememberSaveable(terminalContext.id) { mutableStateOf("") }
    val outputScroll = rememberScrollState()
    val accent = accentForContext(terminalContext)

    LaunchedEffect(terminalLines.size) {
        outputScroll.animateScrollTo(outputScroll.maxValue)
    }

    fun submitCurrent() {
        val trimmed = input.trim()
        if (trimmed.isNotEmpty()) {
            onRunCommand(trimmed)
            input = ""
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)
    ) {
        // Context-tailored quick action & Termux shortcut strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!prefillRunCommand.isNullOrBlank()) {
                AssistChip(
                    onClick = { onRunCommand(prefillRunCommand) },
                    leadingIcon = {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = {
                        Text(
                            text = stringResource(R.string.terminal_chip_run_mode),
                            style = MonoTextStyle,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = Modifier.testTag("${testTagPrefix}_chip_run_mode")
                )
            }
            quickChipsForContext(terminalContext, isAdbConnected).forEach { (label, cmd) ->
                AssistChip(
                    onClick = { onRunCommand(cmd) },
                    label = { Text(label, style = MonoTextStyle, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("${testTagPrefix}_chip_${label.replace(" ", "_").lowercase()}")
                )
            }
            AssistChip(
                onClick = onOpenTermux,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                },
                label = {
                    Text(
                        text = if (termuxInstalled) {
                            stringResource(R.string.terminal_chip_termux)
                        } else {
                            stringResource(R.string.terminal_chip_get_termux)
                        },
                        style = MonoTextStyle,
                        maxLines = 1,
                        softWrap = false
                    )
                },
                modifier = Modifier.testTag("${testTagPrefix}_chip_termux")
            )
            AssistChip(
                onClick = { onRunCommand("clear") },
                label = { Text("clear", style = MonoTextStyle, maxLines = 1, softWrap = false) },
                modifier = Modifier.testTag("${testTagPrefix}_chip_clear")
            )
        }

        // Terminal output viewport
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = if (compact) 76.dp else 112.dp, max = if (compact) 160.dp else 240.dp)
                    .verticalScroll(outputScroll)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                val promptHost = connectedEndpoint?.substringBefore(':') ?: "local"
                Text(
                    text = "docklink@$promptHost:${terminalContext.badge}~ · ${if (isAdbConnected) "ADB LIVE" else terminalContext.eyebrow}",
                    style = MonoTextStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                    fontWeight = FontWeight.SemiBold,
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val visibleLines = terminalLines.takeLast(if (compact) 14 else 32)
                if (visibleLines.isEmpty()) {
                    Text(
                        text = stringResource(R.string.terminal_empty_hint),
                        style = MonoTextStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    visibleLines.forEach { line ->
                        TerminalLineText(line = line, small = true)
                    }
                }
            }
        }

        // Command input row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = {
                    Text(
                        text = terminalContext.placeholder,
                        style = MonoTextStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                singleLine = true,
                textStyle = MonoTextStyle,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { submitCurrent() }),
                modifier = Modifier
                    .weight(1f)
                    .testTag("${testTagPrefix}_input")
            )
            Button(
                onClick = ::submitCurrent,
                enabled = input.isNotBlank(),
                contentPadding = PaddingValues(horizontal = if (compact) 12.dp else 14.dp, vertical = 8.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("${testTagPrefix}_run_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                if (!compact) {
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.action_send_command),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            if (onPickApkForTarget != null) {
                OutlinedButton(
                    onClick = onPickApkForTarget,
                    enabled = isAdbConnected,
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("${testTagPrefix}_push_apk_btn")
                ) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = "Push APK via ADB", modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

/**
 * Full-screen context-aware Terminal overlay used in-place on Dock, Stream, Control, and Link.
 * Handles system Back via [BackHandler] and keeps each tab's prompt, quick actions, and history focused.
 */
@Composable
fun DockTerminalOverlay(
    terminalContext: DockTerminalContext,
    adbState: AdbConnectionState,
    connectedEndpoint: String?,
    statusSubtitle: String,
    terminalLines: List<String>,
    termuxInstalled: Boolean,
    prefillCommand: String? = null,
    onConsumePrefill: () -> Unit = {},
    quickRunCommand: String? = null,
    onRunCommand: (String) -> Unit,
    onOpenTermux: () -> Unit,
    onPickApkForTarget: (() -> Unit)? = null,
    onHideDeck: (() -> Unit)? = null,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onClose)

    val isAdbConnected = adbState == AdbConnectionState.CONNECTED
    val accent = accentForContext(terminalContext)
    var input by rememberSaveable(terminalContext.id) { mutableStateOf("") }
    val outputScroll = rememberScrollState()

    LaunchedEffect(prefillCommand) {
        if (!prefillCommand.isNullOrBlank()) {
            input = prefillCommand
            onConsumePrefill()
        }
    }

    LaunchedEffect(terminalLines.size) {
        outputScroll.animateScrollTo(outputScroll.maxValue)
    }

    fun submitCurrent() {
        val trimmed = input.trim()
        if (trimmed.isNotEmpty()) {
            onRunCommand(trimmed)
            input = ""
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier
            .fillMaxSize()
            .testTag("terminal_overlay_${terminalContext.id}")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = terminalContext.eyebrow,
                        style = MaterialTheme.typography.labelMedium,
                        color = accent
                    )
                    Text(
                        text = statusSubtitle.ifBlank { terminalContext.title },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onPickApkForTarget != null) {
                        OutlinedButton(
                            onClick = onPickApkForTarget,
                            enabled = isAdbConnected,
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("terminal_overlay_push_apk_btn")
                        ) {
                            Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("APK", maxLines = 1, softWrap = false)
                        }
                    }
                    FilledTonalButton(
                        onClick = onOpenTermux,
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("terminal_overlay_termux_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(
                                if (termuxInstalled) R.string.terminal_chip_termux else R.string.terminal_chip_get_termux
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("terminal_overlay_close_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close terminal"
                        )
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Context-tailored quick command strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onHideDeck != null) {
                    AssistChip(
                        onClick = onHideDeck,
                        leadingIcon = {
                            Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = {
                            Text(
                                text = "Remove Deck",
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier.testTag("terminal_overlay_hide_deck_btn")
                    )
                }
                if (!quickRunCommand.isNullOrBlank()) {
                    AssistChip(
                        onClick = { onRunCommand(quickRunCommand) },
                        leadingIcon = {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = {
                            Text(
                                text = stringResource(R.string.terminal_chip_run_mode),
                                style = MonoTextStyle,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier.testTag("terminal_overlay_run_mode_chip")
                    )
                }
                quickChipsForContext(terminalContext, isAdbConnected).forEach { (label, cmd) ->
                    AssistChip(
                        onClick = { onRunCommand(cmd) },
                        label = { Text(label, style = MonoTextStyle, maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("terminal_overlay_chip_${label.replace(" ", "_").lowercase()}")
                    )
                }
                AssistChip(
                    onClick = { onRunCommand("clear") },
                    label = { Text("clear", style = MonoTextStyle, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("terminal_overlay_chip_clear")
                )
            }

            // Full-height terminal screen
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(outputScroll)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val promptHost = connectedEndpoint?.substringBefore(':') ?: "local"
                    Text(
                        text = "docklink@$promptHost:${terminalContext.badge}~ · ${terminalContext.title.uppercase()}",
                        style = MonoTextStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                        fontWeight = FontWeight.SemiBold,
                        color = accent
                    )
                    Spacer(Modifier.height(2.dp))
                    if (terminalLines.isEmpty()) {
                        Text(
                            text = stringResource(R.string.terminal_empty_hint),
                            style = MonoTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        terminalLines.forEach { line ->
                            TerminalLineText(line = line, small = false)
                        }
                    }
                }
            }

            // Bottom command prompt bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = {
                        Text(
                            text = terminalContext.placeholder,
                            style = MonoTextStyle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    textStyle = MonoTextStyle,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { submitCurrent() }),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("terminal_overlay_input")
                )
                Button(
                    onClick = ::submitCurrent,
                    enabled = input.isNotBlank(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("terminal_overlay_send_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.action_send_command), maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
private fun TerminalLineText(line: String, small: Boolean) {
    val lineColor = when {
        line.startsWith("$") -> MaterialTheme.colorScheme.primary
        line.startsWith("error:") || line.startsWith("pair error:") -> MaterialTheme.colorScheme.error
        line.startsWith("[ok]") || line.startsWith("[pkg]") || line.startsWith("Successfully paired") ->
            MaterialTheme.colorScheme.secondary
        line.startsWith("note:") || line.startsWith("usage:") -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.onSurface
    }
    Text(
        text = line,
        style = if (small) MonoTextStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize) else MonoTextStyle,
        color = lineColor
    )
}

/**
 * Compact 48dp top-bar Terminal pill designed to sit cleanly alongside Link's Auto pill
 * and Control's BT/ADB/GS transport pill.
 */
@Composable
fun CompactTerminalIconPill(
    onClick: () -> Unit,
    contentDescription: String,
    testTag: String,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER")
    accentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .widthIn(min = 48.dp)
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Terminal,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Compact Termux external app icon button with 48dp minimum touch target.
 */
@Composable
fun TermuxShortcutIconButton(
    termuxInstalled: Boolean,
    onOpenTermux: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "termux_shortcut_icon_button"
) {
    IconButton(
        onClick = onOpenTermux,
        modifier = modifier.testTag(testTag)
    ) {
        Icon(
            imageVector = Icons.Filled.Terminal,
            contentDescription = if (termuxInstalled) {
                stringResource(R.string.action_open_termux)
            } else {
                stringResource(R.string.action_get_termux)
            },
            tint = if (termuxInstalled) {
                MaterialTheme.colorScheme.secondary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.size(18.dp)
        )
    }
}
