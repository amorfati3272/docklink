package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.model.RemoteMode
import com.example.ui.icons.filled.DesktopWindows
import com.example.ui.icons.filled.Devices
import com.example.ui.icons.filled.ExpandLess
import com.example.ui.icons.filled.ExpandMore
import com.example.ui.icons.filled.PhoneAndroid

enum class StreamTransportFamily(val label: String, val shortCode: String) {
    SCRCPY("Screen Copy", "SCP"),
    REMOTE_DESKTOP("Remote Desktop", "RD"),
    ALL("All Transports", "ALL")
}

/**
 * Pinned top bar matching ControlScreen and LinkTransportHeader:
 * Expandable mode/status pill + Terminal icon pill + SCP/RD/ALL transport cycle tile.
 */
@Composable
fun StreamTransportHeader(
    activeFamily: StreamTransportFamily,
    activeMode: RemoteMode,
    isStreaming: Boolean,
    statusTitle: String,
    statusSubtitle: String,
    onSelectFamily: (StreamTransportFamily) -> Unit,
    onCycleFamily: () -> Unit,
    onOpenTerminal: () -> Unit,
    modifier: Modifier = Modifier
) {
    var drawerExpanded by rememberSaveable { mutableStateOf(false) }
    val isRdFamily = activeFamily == StreamTransportFamily.REMOTE_DESKTOP
    val isAllFamily = activeFamily == StreamTransportFamily.ALL
    val isRdEffective = isRdFamily || (isAllFamily && activeMode.isPcRemote)
    val dotColor = when {
        isStreaming && isRdEffective -> MaterialTheme.colorScheme.tertiary
        isStreaming -> MaterialTheme.colorScheme.secondary
        isRdFamily -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.75f)
        isAllFamily -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.75f)
        else -> MaterialTheme.colorScheme.outline
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Transparent)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = { drawerExpanded = !drawerExpanded },
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(
                    1.dp,
                    if (isStreaming) dotColor.copy(alpha = 0.65f)
                    else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("stream_connection_drawer_toggle")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = statusTitle,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = statusSubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isStreaming) dotColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = if (drawerExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (drawerExpanded) "Collapse stream modes" else "Switch Screen Copy, Remote Desktop, or All Transports",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            CompactTerminalIconPill(
                onClick = onOpenTerminal,
                contentDescription = "Open Stream Terminal",
                testTag = "stream_header_terminal_btn",
                accentColor = MaterialTheme.colorScheme.primary
            )

            StandardTransportCycleTile(
                label = activeFamily.shortCode,
                icon = when (activeFamily) {
                    StreamTransportFamily.SCRCPY -> Icons.Filled.PhoneAndroid
                    StreamTransportFamily.REMOTE_DESKTOP -> Icons.Filled.DesktopWindows
                    StreamTransportFamily.ALL -> Icons.Filled.Devices
                },
                contentDescription = "Cycle Screen Copy, Remote Desktop, or All Transports",
                containerColor = when {
                    isRdFamily -> MaterialTheme.colorScheme.tertiaryContainer
                    isAllFamily -> MaterialTheme.colorScheme.secondaryContainer
                    else -> MaterialTheme.colorScheme.primaryContainer
                },
                contentColor = when {
                    isRdFamily -> MaterialTheme.colorScheme.onTertiaryContainer
                    isAllFamily -> MaterialTheme.colorScheme.onSecondaryContainer
                    else -> MaterialTheme.colorScheme.onPrimaryContainer
                },
                borderColor = when {
                    isRdFamily -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.65f)
                    isAllFamily -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)
                    else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                },
                onClick = onCycleFamily,
                testTag = "stream_transport_cycle_btn"
            )
        }

        AnimatedVisibility(
            visible = drawerExpanded,
            enter = DockMotion.panelEnter,
            exit = DockMotion.panelExit
        ) {
            val orderedFamilies = listOf(
                StreamTransportFamily.ALL,
                StreamTransportFamily.SCRCPY,
                StreamTransportFamily.REMOTE_DESKTOP
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    orderedFamilies.forEach { family ->
                        FilterChip(
                            selected = activeFamily == family,
                            onClick = {
                                onSelectFamily(family)
                                drawerExpanded = false
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = when (family) {
                                        StreamTransportFamily.REMOTE_DESKTOP -> Icons.Filled.DesktopWindows
                                        StreamTransportFamily.SCRCPY -> Icons.Filled.PhoneAndroid
                                        StreamTransportFamily.ALL -> Icons.Filled.Devices
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = "${family.label} (${family.shortCode})",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("stream_family_chip_${family.shortCode.lowercase()}")
                        )
                    }
                }
                Text(
                    text = when (activeFamily) {
                        StreamTransportFamily.ALL ->
                            "Active: ${activeMode.title} • Showing all Screen Copy & Remote Desktop transports"
                        StreamTransportFamily.REMOTE_DESKTOP ->
                            "Active: ${activeMode.title} • Tap RD/ALL/SCP tile to switch transports"
                        StreamTransportFamily.SCRCPY ->
                            "Active: ${activeMode.title} • Tap SCP/RD/ALL tile to switch transports"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
