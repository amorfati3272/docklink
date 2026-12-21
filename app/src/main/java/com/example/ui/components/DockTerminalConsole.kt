package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.model.AdbConnectionState
import com.example.ui.icons.automirrored.filled.OpenInNew
import com.example.ui.icons.filled.FolderOpen
import com.example.ui.icons.filled.Terminal
import com.example.ui.theme.MonoTextStyle

/**
 * Reusable unified DockLink Terminal surface shared by Stream (inline mini-terminal),
 * Link (full console), and Hub (administration terminal).
 * Runs built-in mode commands (`scrcpy`, `moonlight`, `steamlink`, `xfreerdp`, `vncviewer`, etc.),
 * built-in mode package commands (`pkg list`, `pkg install`, `pkg remove`, `pkg disable`),
 * Wireless ADB shell pass-through, and includes a zero-permission external Termux shortcut.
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
    compact: Boolean = false,
    prefillRunCommand: String? = null,
    onPickApkForTarget: (() -> Unit)? = null,
    testTagPrefix: String = "dock_terminal"
) {
    val isAdbConnected = adbState == AdbConnectionState.CONNECTED
    var input by rememberSaveable { mutableStateOf("") }
    val outputScroll = rememberScrollState()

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
        // Quick action & Termux shortcut strip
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
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("${testTagPrefix}_chip_run_mode")
                )
            }
            AssistChip(
                onClick = { onRunCommand("pkg list") },
                label = { Text("pkg list", style = MonoTextStyle, maxLines = 1, softWrap = false) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("${testTagPrefix}_chip_pkg_list")
            )
            AssistChip(
                onClick = { onRunCommand("status") },
                label = { Text("status", style = MonoTextStyle, maxLines = 1, softWrap = false) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("${testTagPrefix}_chip_status")
            )
            AssistChip(
                onClick = { onRunCommand("help") },
                label = { Text("help", style = MonoTextStyle, maxLines = 1, softWrap = false) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("${testTagPrefix}_chip_help")
            )
            if (isAdbConnected) {
                AssistChip(
                    onClick = { onRunCommand("wm size") },
                    label = { Text("wm size", style = MonoTextStyle, maxLines = 1, softWrap = false) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("${testTagPrefix}_chip_wm_size")
                )
                AssistChip(
                    onClick = { onRunCommand("dumpsys battery | grep level") },
                    label = { Text("battery", style = MonoTextStyle, maxLines = 1, softWrap = false) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("${testTagPrefix}_chip_battery")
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
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("${testTagPrefix}_chip_termux")
            )
            AssistChip(
                onClick = { onRunCommand("clear") },
                label = { Text("clear", style = MonoTextStyle, maxLines = 1, softWrap = false) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("${testTagPrefix}_chip_clear")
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
                    text = "docklink@$promptHost:~ · ${if (isAdbConnected) "ADB LIVE" else "LOCAL MODE CLI"}",
                    style = MonoTextStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.tertiary,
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
                            style = MonoTextStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                            color = lineColor
                        )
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
                        text = stringResource(R.string.terminal_input_placeholder),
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
                        .testTag("hub_adb_push_apk_btn")
                ) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = "Push APK", modifier = Modifier.size(16.dp))
                }
            }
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
