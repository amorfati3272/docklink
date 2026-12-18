package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.model.AdbConnectionState
import com.example.data.DockSettings
import com.example.data.local.AppShortcutEntity
import com.example.data.local.SessionLogEntity
import com.example.ui.DockUiState

private enum class HubSection(val label: String) {
    WEB_HUB("Web Hub & Watch"),
    SHORTCUTS("Shortcuts & Forks")
}

/**
 * Unified Hub screen merging upgraded Local Web Hub + Wear OS ADB Installer
 * and Ecosystem Shortcuts (Moonlight V+ forks, Sunshine, Tailscale, custom panels).
 */
@Composable
fun HubScreen(
    uiState: DockUiState,
    settings: DockSettings,
    adbState: AdbConnectionState,
    isRunning: Boolean,
    activePort: Int,
    clientCount: Int,
    lastError: String?,
    sessionLogs: List<SessionLogEntity>,
    shortcuts: List<AppShortcutEntity>,
    onToggleHub: () -> Unit,
    onUpdatePort: (Int) -> Unit,
    onRotatePin: () -> Unit,
    onSetKeepScreenOn: (Boolean) -> Unit,
    onClearLogs: () -> Unit,
    onOpenWearPreview: () -> Unit,
    onInstallSelfToTarget: () -> Unit,
    onPickCustomApkForTarget: () -> Unit,
    onLaunchSelfOnTarget: () -> Unit,
    onLaunchShortcut: (AppShortcutEntity) -> Unit,
    onProbeHost: (AppShortcutEntity) -> Unit,
    onUpdateSunshineEndpoint: (String, Int) -> Unit,
    onSelectMoonlightFork: (String) -> Unit,
    onAddCustomShortcut: (String, String, String) -> Unit,
    onDeleteCustomShortcut: (Long) -> Unit,
    onRefreshEnvironment: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeSection by rememberSaveable { mutableStateOf(HubSection.WEB_HUB) }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FilterChip(
                selected = activeSection == HubSection.WEB_HUB,
                onClick = { activeSection = HubSection.WEB_HUB },
                label = { Text(HubSection.WEB_HUB.label) },
                leadingIcon = {
                    Icon(Icons.Filled.Hub, contentDescription = null, modifier = Modifier.size(18.dp))
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("hub_segment_web_hub")
            )
            FilterChip(
                selected = activeSection == HubSection.SHORTCUTS,
                onClick = { activeSection = HubSection.SHORTCUTS },
                label = { Text(HubSection.SHORTCUTS.label) },
                leadingIcon = {
                    Icon(Icons.Filled.Apps, contentDescription = null, modifier = Modifier.size(18.dp))
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("hub_segment_shortcuts")
            )
        }

        when (activeSection) {
            HubSection.WEB_HUB -> {
                WebHubScreen(
                    uiState = uiState,
                    settings = settings,
                    adbState = adbState,
                    isRunning = isRunning,
                    activePort = activePort,
                    clientCount = clientCount,
                    lastError = lastError,
                    sessionLogs = sessionLogs,
                    onToggleHub = onToggleHub,
                    onUpdatePort = onUpdatePort,
                    onRotatePin = onRotatePin,
                    onSetKeepScreenOn = onSetKeepScreenOn,
                    onClearLogs = onClearLogs,
                    onOpenWearPreview = onOpenWearPreview,
                    onInstallSelfToTarget = onInstallSelfToTarget,
                    onPickCustomApkForTarget = onPickCustomApkForTarget,
                    onLaunchSelfOnTarget = onLaunchSelfOnTarget,
                    modifier = Modifier.weight(1f)
                )
            }

            HubSection.SHORTCUTS -> {
                ShortcutsScreen(
                    uiState = uiState,
                    settings = settings,
                    shortcuts = shortcuts,
                    onLaunchShortcut = onLaunchShortcut,
                    onProbeHost = onProbeHost,
                    onUpdateSunshineEndpoint = onUpdateSunshineEndpoint,
                    onSelectMoonlightFork = onSelectMoonlightFork,
                    onAddCustomShortcut = onAddCustomShortcut,
                    onDeleteCustomShortcut = onDeleteCustomShortcut,
                    onRefreshEnvironment = onRefreshEnvironment,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
