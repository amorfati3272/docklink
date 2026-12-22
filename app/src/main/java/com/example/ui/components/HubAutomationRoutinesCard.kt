package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.automation.AutomationRoutine
import com.example.core.automation.AutomationRunState
import com.example.core.automation.AutomationStep
import com.example.core.automation.AutomationStepType
import com.example.ui.icons.filled.Bolt
import com.example.ui.icons.filled.Stop
import com.example.ui.theme.MonoTextStyle

@Composable
fun HubAutomationRoutinesCard(
    routines: List<AutomationRoutine>,
    runState: AutomationRunState,
    onRunRoutine: (AutomationRoutine) -> Unit,
    onCancelRoutine: () -> Unit,
    onAddRoutine: (name: String, description: String, steps: List<AutomationStep>) -> Unit,
    onDeleteRoutine: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showBuilder by rememberSaveable { mutableStateOf(false) }
    var routineName by rememberSaveable { mutableStateOf("") }
    var selectedType by rememberSaveable { mutableStateOf(AutomationStepType.SHELL_COMMAND) }
    var arg1 by rememberSaveable { mutableStateOf("") }
    var arg2 by rememberSaveable { mutableStateOf("") }

    MachinedCard(
        borderColor = if (runState.isRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        modifier = modifier.animateContentSize(animationSpec = DockMotion.sizeSpring)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Filled.Bolt, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                Column {
                    Text("Automation Routines", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        runState.lastStatus,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (runState.lastError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (runState.isRunning) {
                OutlinedButton(
                    onClick = onCancelRoutine,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("automation_cancel_btn")
                ) {
                    Icon(Icons.Filled.Stop, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Stop")
                }
            } else {
                OutlinedButton(
                    onClick = { showBuilder = !showBuilder },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("automation_add_toggle_btn")
                ) {
                    Icon(Icons.Filled.Add, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New")
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            routines.forEach { routine ->
                val isThisRunning = runState.isRunning && runState.activeRoutineId == routine.id
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${routine.name} (${routine.steps.size} steps)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (routine.description.isNotBlank()) {
                                Text(
                                    routine.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (!routine.isBuiltIn) {
                                IconButton(
                                    onClick = { onDeleteRoutine(routine.id) },
                                    modifier = Modifier.testTag("automation_delete_${routine.id}")
                                ) {
                                    Icon(
                                        Icons.Filled.Delete,
                                        contentDescription = "Delete ${routine.name}",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Button(
                                onClick = { onRunRoutine(routine) },
                                enabled = !runState.isRunning,
                                modifier = Modifier.heightIn(min = 48.dp).testTag("automation_run_${routine.id}")
                            ) {
                                Icon(Icons.Filled.PlayArrow, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isThisRunning) "Running" else "Run")
                            }
                        }
                    }
                }
            }
        }

        if (runState.logs.isNotEmpty()) {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    runState.logs.takeLast(4).forEach { line ->
                        Text(
                            line,
                            style = MonoTextStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        AnimatedVisibility(visible = showBuilder) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                OutlinedTextField(
                    value = routineName,
                    onValueChange = { routineName = it },
                    label = { Text("Routine name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("automation_name_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        AutomationStepType.SHELL_COMMAND,
                        AutomationStepType.WAKE_ON_LAN,
                        AutomationStepType.LAUNCH_APP,
                        AutomationStepType.SET_VOLUME,
                        AutomationStepType.SET_DARK_MODE,
                        AutomationStepType.SET_DND,
                        AutomationStepType.QUICK_TOGGLE,
                        AutomationStepType.START_REMOTE_MODE
                    ).forEach { t ->
                        FilterChip(
                            selected = selectedType == t,
                            onClick = { selectedType = t },
                            label = { Text(t.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                OutlinedTextField(
                    value = arg1,
                    onValueChange = { arg1 = it },
                    label = {
                        Text(
                            when (selectedType) {
                                AutomationStepType.SHELL_COMMAND -> "Shell command (ADB/Shizuku)"
                                AutomationStepType.WAKE_ON_LAN -> "MAC address (optional, uses Home PC)"
                                AutomationStepType.LAUNCH_APP -> "Android package name"
                                AutomationStepType.SET_VOLUME -> "Media volume (0–15)"
                                AutomationStepType.SET_DARK_MODE -> "yes / no / auto"
                                AutomationStepType.SET_DND -> "off / priority / alarms / silence"
                                AutomationStepType.QUICK_TOGGLE -> "wifi / bt / mobile_data / tether"
                                AutomationStepType.START_REMOTE_MODE -> "virtual_display / game_mode / moonlight / vnc"
                                else -> "Parameter"
                            }
                        )
                    },
                    singleLine = true,
                    textStyle = MonoTextStyle,
                    modifier = Modifier.fillMaxWidth()
                )
                if (selectedType == AutomationStepType.QUICK_TOGGLE) {
                    OutlinedTextField(
                        value = arg2,
                        onValueChange = { arg2 = it },
                        label = { Text("State (on / off)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Button(
                    onClick = {
                        val name = routineName.trim().ifBlank { selectedType.label }
                        val step = AutomationStep(
                            type = selectedType,
                            label = "${selectedType.label} ${arg1.trim()}".trim(),
                            arg1 = arg1.trim(),
                            arg2 = arg2.trim()
                        )
                        onAddRoutine(name, step.label, listOf(step))
                        routineName = ""
                        arg1 = ""
                        arg2 = ""
                        showBuilder = false
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("automation_save_btn")
                ) {
                    Text("Save Custom Routine")
                }
            }
        }
    }
}
