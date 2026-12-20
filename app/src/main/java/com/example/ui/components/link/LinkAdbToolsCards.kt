package com.example.ui.components.link

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.model.AdbConnectionState
import com.example.ui.components.MachinedCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.TelemetryPill
import com.example.ui.theme.MonoTextStyle

@Composable
fun LinkAdbRemoteInstallCard(
    adbState: AdbConnectionState,
    isInstallingSelf: Boolean,
    onInstallSelfToTarget: () -> Unit,
    onLaunchSelfOnTarget: () -> Unit,
    onPickCustomApkForTarget: () -> Unit,
    modifier: Modifier = Modifier
) {
    MachinedCard(
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
        modifier = modifier
    ) {
        SectionHeader(
            title = "ADB Remote Install",
            icon = Icons.Filled.Download,
            trailing = {
                TelemetryPill(
                    label = if (adbState == AdbConnectionState.CONNECTED) "ADB READY" else "CONNECT ADB",
                    dotColor = if (adbState == AdbConnectionState.CONNECTED) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.outline
                    }
                )
            }
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onInstallSelfToTarget,
                enabled = adbState == AdbConnectionState.CONNECTED && !isInstallingSelf,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("link_install_docklink_adb_button")
            ) {
                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (isInstallingSelf) "Installing..." else "Install DockLink",
                    fontWeight = FontWeight.Bold
                )
            }
            OutlinedButton(
                onClick = onLaunchSelfOnTarget,
                enabled = adbState == AdbConnectionState.CONNECTED,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("link_launch_docklink_adb_button")
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Launch")
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = onPickCustomApkForTarget,
            enabled = adbState == AdbConnectionState.CONNECTED && !isInstallingSelf,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("link_pick_apk_adb_button")
        ) {
            Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Push .APK")
        }
    }
}

@Composable
fun LinkAdbShellConsoleCard(
    adbState: AdbConnectionState,
    adbShellOutput: List<String>,
    onRunShellCommand: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var shellExpanded by rememberSaveable { mutableStateOf(false) }
    var shellInput by rememberSaveable { mutableStateOf("") }

    MachinedCard(modifier = modifier) {
        SectionHeader(
            title = stringResource(R.string.section_adb_console),
            icon = Icons.Filled.Terminal,
            trailing = {
                IconButton(
                    onClick = { shellExpanded = !shellExpanded },
                    modifier = Modifier.testTag("toggle_adb_shell_expand_button")
                ) {
                    Icon(
                        imageVector = if (shellExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (shellExpanded) "Collapse ADB shell" else "Expand ADB shell"
                    )
                }
            }
        )

        AnimatedVisibility(visible = shellExpanded) {
            Column {
                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AssistChip(
                        onClick = { onRunShellCommand("wm size") },
                        label = { Text("wm size", style = MonoTextStyle) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("chip_wm_size")
                    )
                    AssistChip(
                        onClick = { onRunShellCommand("dumpsys battery | grep level") },
                        label = { Text("battery", style = MonoTextStyle) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("chip_battery")
                    )
                    AssistChip(
                        onClick = { onRunShellCommand("dumpsys display | grep mDisplayId") },
                        label = { Text("displays", style = MonoTextStyle) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("chip_displays")
                    )
                }

                Spacer(Modifier.height(8.dp))

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        adbShellOutput.takeLast(8).forEach { line ->
                            Text(
                                text = line,
                                style = MonoTextStyle,
                                color = if (line.startsWith("$")) MaterialTheme.colorScheme.primary
                                else if (line.startsWith("error:") || line.startsWith("pair error:")) MaterialTheme.colorScheme.error
                                else if (line.startsWith("Successfully paired")) MaterialTheme.colorScheme.secondary
                                else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = shellInput,
                        onValueChange = { shellInput = it },
                        placeholder = { Text("adb shell command...", style = MonoTextStyle) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("adb_shell_input")
                    )
                    Button(
                        onClick = {
                            onRunShellCommand(shellInput)
                            shellInput = ""
                        },
                        enabled = shellInput.isNotBlank() && adbState == AdbConnectionState.CONNECTED,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("adb_shell_run_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.action_send_command))
                    }
                }
            }
        }
    }
}
