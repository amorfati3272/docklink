package com.example.ui.components.link

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.link.DisplayControlState
import com.example.core.link.QuickTogglesState
import com.example.core.link.SoundMediaState
import com.example.ui.components.MachinedCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SettingToggleChipFlow
import com.example.ui.components.TelemetryPill
import com.example.ui.components.ToggleChipSpec
import com.example.ui.icons.automirrored.filled.OpenInNew
import com.example.ui.icons.filled.Bluetooth
import com.example.ui.icons.filled.BluetoothDisabled
import com.example.ui.icons.filled.BrightnessAuto
import com.example.ui.icons.filled.BrightnessHigh
import com.example.ui.icons.filled.CenterFocusStrong
import com.example.ui.icons.filled.ContentCopy
import com.example.ui.icons.filled.ContentPaste
import com.example.ui.icons.filled.FlashlightOff
import com.example.ui.icons.filled.FlashlightOn
import com.example.ui.icons.filled.Language
import com.example.ui.icons.filled.ScreenLockPortrait
import com.example.ui.icons.filled.SignalCellularAlt
import com.example.ui.icons.filled.ToggleOn
import com.example.ui.icons.filled.Wifi
import com.example.ui.icons.filled.WifiOff
import com.example.ui.icons.filled.WifiTethering
import com.example.ui.icons.filled.WifiTetheringOff
import com.example.ui.theme.MonoTextStyle
import kotlin.math.roundToInt

@Composable
fun LinkQuickToolsSection(
    quickToggles: QuickTogglesState,
    soundMedia: SoundMediaState,
    display: DisplayControlState,
    onToggleQuickSetting: (String, Boolean) -> Unit,
    onMediaAction: (String) -> Unit,
    onSeekMedia: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSelectMediaApp: (String) -> Unit,
    onSetBrightness: (Int) -> Unit,
    onSetAutoBrightness: (Boolean) -> Unit,
    onSetKeepScreenAwake: (Boolean) -> Unit,
    onOpenUrlOnTarget: (String) -> Unit,
    onTakeRemoteScreenshot: () -> Unit,
    onLockRemoteScreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LinkQuickTogglesCard(
            state = quickToggles,
            onToggleQuickSetting = onToggleQuickSetting
        )

        NowPlayingCard(
            media = soundMedia.activeMedia,
            availableMediaApps = soundMedia.availableMediaApps,
            onMediaAction = onMediaAction,
            onSeekMedia = onSeekMedia,
            onToggleShuffle = onToggleShuffle,
            onCycleRepeat = onCycleRepeat,
            onSelectMediaApp = onSelectMediaApp
        )

        LinkQuickBrightnessCard(
            state = display,
            onSetBrightness = onSetBrightness,
            onSetAutoBrightness = onSetAutoBrightness,
            onSetKeepScreenAwake = onSetKeepScreenAwake
        )

        LinkQuickActionsCard(
            onOpenUrlOnTarget = onOpenUrlOnTarget,
            onTakeRemoteScreenshot = onTakeRemoteScreenshot,
            onLockRemoteScreen = onLockRemoteScreen
        )
    }
}

@Composable
private fun LinkQuickTogglesCard(
    state: QuickTogglesState,
    onToggleQuickSetting: (String, Boolean) -> Unit
) {
    val activeCount = listOf(
        state.wifiEnabled,
        state.bluetoothEnabled,
        state.flashlightEnabled,
        state.tetherEnabled,
        state.mobileDataEnabled
    ).count { it }

    MachinedCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionHeader(
                title = "Quick Toggles & Connectivity",
                icon = Icons.Filled.ToggleOn,
                trailing = {
                    TelemetryPill(
                        label = "$activeCount/5 ON",
                        dotColor = if (activeCount > 0) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline
                    )
                }
            )

            // Compact target Wi-Fi network + Local IP readout
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("link_quick_connectivity_readout")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "WI-FI NETWORK",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        Text(
                            text = state.wifiSsid.ifBlank { if (state.wifiEnabled) "Connected" else "Disconnected" },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "LOCAL IP",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        Text(
                            text = state.localIp.ifBlank { "Unavailable" },
                            style = MonoTextStyle,
                            fontWeight = FontWeight.Medium,
                            color = if (state.localIp.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // 2-column tactile toggle grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickToggleTile(
                    label = "Wi-Fi",
                    enabled = state.wifiEnabled,
                    activeIcon = Icons.Filled.Wifi,
                    inactiveIcon = Icons.Filled.WifiOff,
                    onClick = { onToggleQuickSetting("wifi", !state.wifiEnabled) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("link_quick_toggle_wifi")
                )
                QuickToggleTile(
                    label = "Bluetooth",
                    enabled = state.bluetoothEnabled,
                    activeIcon = Icons.Filled.Bluetooth,
                    inactiveIcon = Icons.Filled.BluetoothDisabled,
                    onClick = { onToggleQuickSetting("bt", !state.bluetoothEnabled) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("link_quick_toggle_bt")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickToggleTile(
                    label = "Flashlight",
                    enabled = state.flashlightEnabled,
                    activeIcon = Icons.Filled.FlashlightOn,
                    inactiveIcon = Icons.Filled.FlashlightOff,
                    onClick = { onToggleQuickSetting("flashlight", !state.flashlightEnabled) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("link_quick_toggle_flashlight")
                )
                QuickToggleTile(
                    label = "Hotspot",
                    enabled = state.tetherEnabled,
                    activeIcon = Icons.Filled.WifiTethering,
                    inactiveIcon = Icons.Filled.WifiTetheringOff,
                    onClick = { onToggleQuickSetting("tether", !state.tetherEnabled) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("link_quick_toggle_tether")
                )
            }

            QuickToggleTile(
                label = "Mobile Data",
                enabled = state.mobileDataEnabled,
                activeIcon = Icons.Filled.SignalCellularAlt,
                inactiveIcon = Icons.Filled.SignalCellularAlt,
                onClick = { onToggleQuickSetting("mobile_data", !state.mobileDataEnabled) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("link_quick_toggle_mobile_data")
            )
        }
    }
}

@Composable
private fun QuickToggleTile(
    label: String,
    enabled: Boolean,
    activeIcon: ImageVector,
    inactiveIcon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (enabled) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (enabled) {
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = modifier.heightIn(min = 56.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (enabled) activeIcon else inactiveIcon,
                contentDescription = "$label ${if (enabled) "on" else "off"}",
                tint = if (enabled) {
                    MaterialTheme.colorScheme.secondary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(20.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (enabled) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (enabled) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (enabled) "ON" else "OFF",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (enabled) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun LinkQuickBrightnessCard(
    state: DisplayControlState,
    onSetBrightness: (Int) -> Unit,
    onSetAutoBrightness: (Boolean) -> Unit,
    onSetKeepScreenAwake: (Boolean) -> Unit
) {
    var localBright by remember(state.brightness) { mutableFloatStateOf(state.brightness.toFloat()) }
    val pct = ((localBright / 255f) * 100f).roundToInt().coerceIn(0, 100)

    CollapsibleLinkCard(
        title = stringResource(R.string.link_brightness_label),
        icon = Icons.Filled.BrightnessHigh,
        testTag = "link_quick_card_brightness",
        initiallyExpanded = true,
        collapsedSummary = "$pct% • ${if (state.autoBrightness) "Auto" else "Manual"}",
        trailing = {
            Text(
                text = "$pct%",
                style = MonoTextStyle,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    ) {
        Slider(
            value = localBright,
            onValueChange = { localBright = it },
            onValueChangeFinished = { onSetBrightness(localBright.roundToInt()) },
            valueRange = 1f..255f,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("link_quick_brightness_slider")
        )

        SettingToggleChipFlow(
            items = listOf(
                ToggleChipSpec(
                    label = stringResource(R.string.link_auto_brightness),
                    selected = state.autoBrightness,
                    onToggle = onSetAutoBrightness,
                    testTag = "link_quick_auto_brightness_switch",
                    icon = Icons.Filled.BrightnessAuto
                ),
                ToggleChipSpec(
                    label = stringResource(R.string.link_keep_awake),
                    selected = state.keepScreenAwake,
                    onToggle = onSetKeepScreenAwake,
                    testTag = "link_quick_keep_awake_switch"
                )
            )
        )
    }
}

@Composable
private fun LinkQuickActionsCard(
    onOpenUrlOnTarget: (String) -> Unit,
    onTakeRemoteScreenshot: () -> Unit,
    onLockRemoteScreen: () -> Unit
) {
    var urlDraft by rememberSaveable { mutableStateOf("") }

    MachinedCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionHeader(
                title = "Quick Actions",
                icon = Icons.Filled.Language
            )

            // Send URL to open immediately in target browser
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Open URL on Target Browser",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = urlDraft,
                        onValueChange = { urlDraft = it },
                        placeholder = { Text("https://example.com") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Language,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Send
                        ),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (urlDraft.isNotBlank()) {
                                    onOpenUrlOnTarget(urlDraft)
                                    urlDraft = ""
                                }
                            }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("link_quick_url_input")
                    )
                    Button(
                        onClick = {
                            if (urlDraft.isNotBlank()) {
                                onOpenUrlOnTarget(urlDraft)
                                urlDraft = ""
                            }
                        },
                        enabled = urlDraft.trim().isNotBlank(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        modifier = Modifier
                            .heightIn(min = 52.dp)
                            .testTag("link_quick_open_url_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "Open URL on target browser",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Open", maxLines = 1, softWrap = false)
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Remote Screenshot & Lock Screen quick actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onTakeRemoteScreenshot,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("link_quick_screenshot_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.CenterFocusStrong,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Screenshot",
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onLockRemoteScreen,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("link_quick_lock_screen_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ScreenLockPortrait,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Lock Screen",
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
internal fun LinkClipboardCard(
    clipboardAllowedForTarget: Boolean,
    lastClipboardPreview: String,
    onPushClipboard: () -> Unit,
    onPullClipboard: () -> Unit
) {
    CollapsibleLinkCard(
        title = "Clipboard Copy & Paste",
        icon = Icons.Filled.ContentPaste,
        testTag = "link_card_clipboard",
        initiallyExpanded = true,
        collapsedSummary = if (clipboardAllowedForTarget) "Push • Pull" else "Revoked in Saved Devices",
        trailing = {
            TelemetryPill(
                label = if (clipboardAllowedForTarget) "ALLOWED" else "REVOKED",
                dotColor = if (clipboardAllowedForTarget) {
                    MaterialTheme.colorScheme.secondary
                } else {
                    MaterialTheme.colorScheme.error
                }
            )
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!clipboardAllowedForTarget) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("link_clipboard_permission_revoked_banner")
                ) {
                    Text(
                        text = "Clipboard copy & paste is revoked for this device. Re-enable it in Saved Devices.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onPushClipboard,
                    enabled = clipboardAllowedForTarget,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("link_clipboard_push_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentPaste,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Push Clipboard",
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onPullClipboard,
                    enabled = clipboardAllowedForTarget,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("link_clipboard_pull_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Pull Clipboard",
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (lastClipboardPreview.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("link_clipboard_preview")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "LAST SYNCED CLIPBOARD",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = lastClipboardPreview,
                            style = MonoTextStyle,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
