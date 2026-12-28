package com.example.ui.components.link

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.core.link.DisplayControlState
import com.example.core.link.LinkAndroidCompatibilityResolver
import com.example.core.link.LinkDeviceCompatibilityReport
import com.example.core.link.LinkFeatureCompatibility
import com.example.core.link.LinkSupportTier
import com.example.core.link.QuickTogglesState
import com.example.core.link.SoundMediaState
import com.example.ui.components.DockCompactOutlinedButton
import com.example.ui.components.DockCompactTonalButton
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
import com.example.ui.icons.filled.Security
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
    showWriteSettingsHint: Boolean = false,
    onOpenWriteSettings: () -> Unit = {},
    onToggleQuickSetting: (String, Boolean) -> Unit,
    onMediaAction: (String) -> Unit,
    onSeekMedia: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSelectMediaApp: (String) -> Unit,
    pinnedMediaApps: List<Pair<String, String>> = emptyList(),
    onTogglePinMediaApp: (String, String) -> Unit = { _, _ -> },
    onSetBrightness: (Int) -> Unit,
    onSetAutoBrightness: (Boolean) -> Unit,
    onSetKeepScreenAwake: (Boolean) -> Unit,
    onTakeRemoteScreenshot: () -> Unit,
    onLockRemoteScreen: () -> Unit,
    isPrivilegedShellActive: Boolean = false,
    isControllingLocalDevice: Boolean = true,
    isDirectPeerConnected: Boolean = false,
    targetDeviceName: String? = null,
    targetSdkInt: Int = 0,
    isTvTarget: Boolean = false,
    isWatchTarget: Boolean = false,
    clipboardAllowedForTarget: Boolean = true,
    lastClipboardPreview: String = "",
    onPushClipboard: () -> Unit = {},
    onPullClipboard: () -> Unit = {},
    onOpenUrlOnTarget: (String) -> Unit = {},
    onOpenUrlOnTargetWithResult: ((String, () -> Unit) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val showMobileDataToggle = remember(context, isControllingLocalDevice, isTvTarget, isWatchTarget) {
        if (isTvTarget || isWatchTarget) false
        else if (isControllingLocalDevice) {
            runCatching {
                context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
            }.getOrDefault(true)
        } else true
    }
    val effectiveSdkInt = if (!isControllingLocalDevice && targetSdkInt > 0) targetSdkInt else Build.VERSION.SDK_INT
    val compatibilityReport = remember(
        context,
        isPrivilegedShellActive,
        showWriteSettingsHint,
        isControllingLocalDevice,
        isDirectPeerConnected,
        effectiveSdkInt,
        targetSdkInt
    ) {
        val canWrite = if (isControllingLocalDevice) {
            runCatching { Settings.System.canWrite(context) }.getOrDefault(false)
        } else {
            false
        }
        val hasDnd = if (isControllingLocalDevice) {
            runCatching {
                (context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)
                    ?.isNotificationPolicyAccessGranted == true
            }.getOrDefault(false)
        } else {
            false
        }
        val hasBtConnect = if (isControllingLocalDevice) {
            Build.VERSION.SDK_INT < Build.VERSION_CODES.S || runCatching {
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                    PackageManager.PERMISSION_GRANTED
            }.getOrDefault(false)
        } else {
            effectiveSdkInt < Build.VERSION_CODES.S
        }
        LinkAndroidCompatibilityResolver.resolveForDevice(
            sdkInt = effectiveSdkInt,
            releaseLabel = if (!isControllingLocalDevice && targetSdkInt > 0) {
                "API $targetSdkInt"
            } else {
                Build.VERSION.RELEASE ?: effectiveSdkInt.toString()
            },
            privilegedShellActive = isPrivilegedShellActive,
            canWriteSettings = canWrite,
            hasDndPolicyAccess = hasDnd,
            hasBluetoothConnect = hasBtConnect,
            isControllingLocalDevice = isControllingLocalDevice,
            isDirectPeerConnected = isDirectPeerConnected
        )
    }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (showWriteSettingsHint) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("link_quick_write_settings_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Security,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.link_allow_system_settings_title),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.link_allow_system_settings_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    FilledTonalButton(
                        onClick = onOpenWriteSettings,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("link_quick_write_settings_chip")
                    ) {
                        Text(
                            text = stringResource(R.string.link_allow_btn),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        LinkQuickTogglesCard(
            state = quickToggles,
            compatibilityById = compatibilityReport.features.associateBy { it.id },
            showMobileData = showMobileDataToggle,
            onToggleQuickSetting = onToggleQuickSetting
        )

        NowPlayingCard(
            media = soundMedia.activeMedia,
            availableMediaApps = soundMedia.availableMediaApps,
            pinnedMediaApps = pinnedMediaApps,
            onMediaAction = onMediaAction,
            onSeekMedia = onSeekMedia,
            onToggleShuffle = onToggleShuffle,
            onCycleRepeat = onCycleRepeat,
            onSelectMediaApp = onSelectMediaApp,
            onTogglePinMediaApp = onTogglePinMediaApp,
            showQuantizedSeekHint = !isDirectPeerConnected && !isControllingLocalDevice
        )

        LinkQuickBrightnessCard(
            state = display,
            onSetBrightness = onSetBrightness,
            onSetAutoBrightness = onSetAutoBrightness,
            onSetKeepScreenAwake = onSetKeepScreenAwake
        )

        LinkQuickActionsCard(
            onTakeRemoteScreenshot = onTakeRemoteScreenshot,
            onLockRemoteScreen = onLockRemoteScreen
        )

        if (!isControllingLocalDevice) {
            LinkClipboardCard(
                clipboardAllowedForTarget = clipboardAllowedForTarget,
                lastClipboardPreview = lastClipboardPreview,
                onPushClipboard = onPushClipboard,
                onPullClipboard = onPullClipboard
            )
        }

        LinkOpenUrlCard(
            onOpenUrlOnTarget = onOpenUrlOnTarget,
            onOpenUrlOnTargetWithResult = onOpenUrlOnTargetWithResult
        )

        LinkAndroidSupportMatrixCard(
            report = compatibilityReport,
            isControllingLocalDevice = isControllingLocalDevice,
            targetDeviceName = targetDeviceName,
            targetSdkInt = targetSdkInt
        )
    }
}

@Composable
private fun LinkQuickTogglesCard(
    state: QuickTogglesState,
    compatibilityById: Map<String, LinkFeatureCompatibility>,
    showMobileData: Boolean = true,
    onToggleQuickSetting: (String, Boolean) -> Unit
) {
    val summary = buildList {
        add(if (state.wifiEnabled) state.wifiSsid.ifBlank { "Wi-Fi" } else "Wi-Fi Off")
        if (state.bluetoothEnabled) add("BT")
        if (state.flashlightEnabled) add("Torch")
        if (state.tetherEnabled) add("Hotspot")
    }.joinToString(" • ")

    CollapsibleLinkCard(
        title = "Quick Toggles & Connectivity",
        icon = Icons.Filled.ToggleOn,
        testTag = "link_quick_card_toggles",
        initiallyExpanded = true,
        collapsedSummary = summary
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {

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
                    methodLabel = compatibilityById["wifi"]?.tier?.badgeLabel,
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
                    methodLabel = compatibilityById["bt"]?.tier?.badgeLabel,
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
                    methodLabel = compatibilityById["flashlight"]?.tier?.badgeLabel,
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
                    methodLabel = compatibilityById["tether"]?.tier?.badgeLabel,
                    activeIcon = Icons.Filled.WifiTethering,
                    inactiveIcon = Icons.Filled.WifiTetheringOff,
                    onClick = { onToggleQuickSetting("tether", !state.tetherEnabled) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("link_quick_toggle_tether")
                )
            }

            if (showMobileData) {
                QuickToggleTile(
                    label = "Mobile Data",
                    enabled = state.mobileDataEnabled,
                    methodLabel = compatibilityById["mobile_data"]?.tier?.badgeLabel,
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
}

@Composable
private fun QuickToggleTile(
    label: String,
    enabled: Boolean,
    methodLabel: String? = null,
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
                    text = buildString {
                        append(if (enabled) "ON" else "OFF")
                        if (!methodLabel.isNullOrBlank()) {
                            append(" · ")
                            append(methodLabel)
                        }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (enabled) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun LinkAndroidSupportMatrixCard(
    report: LinkDeviceCompatibilityReport,
    isControllingLocalDevice: Boolean = true,
    targetDeviceName: String? = null,
    targetSdkInt: Int = 0
) {
    val grantedColor = MaterialTheme.colorScheme.secondary
    val grantedContainer = MaterialTheme.colorScheme.secondaryContainer
    val summaryText = if (isControllingLocalDevice) {
        "Android ${report.releaseLabel} (API ${report.sdkInt}) · ${report.grantedReadyCount}/${report.features.size} Ready"
    } else if (targetSdkInt > 0) {
        "Target API $targetSdkInt · ${report.grantedReadyCount}/${report.features.size} Ready"
    } else {
        "Estimated from API ${report.sdkInt} · ${report.grantedReadyCount}/${report.features.size} Ready"
    }

    CollapsibleLinkCard(
        title = "Android Version Matrix",
        icon = Icons.Filled.Security,
        testTag = "link_quick_card_os_matrix",
        initiallyExpanded = false,
        collapsedSummary = summaryText,
        trailing = {
            TelemetryPill(
                label = "${report.grantedReadyCount}/${report.features.size} Ready",
                dotColor = grantedColor,
                containerColor = grantedContainer.copy(alpha = 0.55f)
            )
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val headerText = if (isControllingLocalDevice) {
                        "This device: Android ${report.releaseLabel} (API ${report.sdkInt})"
                    } else {
                        val name = targetDeviceName?.takeIf { it.isNotBlank() } ?: "Remote device"
                        val remoteSdk = if (targetSdkInt > 0) "API $targetSdkInt" else "target permissions unknown"
                        "Target: $name ($remoteSdk · ${report.grantedReadyCount}/${report.features.size} Ready)"
                    }
                    Text(
                        text = headerText,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${report.grantedReadyCount} Ready (Green) · ${report.features.size - report.grantedReadyCount} Needs Access / Panel / ADB",
                        style = MaterialTheme.typography.bodySmall,
                        color = grantedColor,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = if (isControllingLocalDevice) {
                            "Green rows are granted and ready to execute immediately; amber/neutral rows need a permission grant, System Panel, or Local ADB."
                        } else {
                            "Note: permission grants reflect this controller's baseline; remote target API is ${if (targetSdkInt > 0) "API $targetSdkInt" else "unknown"} and ADB cannot toggle hardware torch."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            report.features.forEach { feature ->
                val tierColor = when {
                    feature.isGrantedReady -> grantedColor
                    feature.tier == LinkSupportTier.LIMITED -> MaterialTheme.colorScheme.error
                    feature.tier == LinkSupportTier.PERMISSION_API ||
                        feature.tier == LinkSupportTier.PRIVILEGED_BRIDGE -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                val rowBg = if (feature.isGrantedReady) {
                    grantedContainer.copy(alpha = 0.34f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                }
                val rowBorder = if (feature.isGrantedReady) {
                    grantedColor.copy(alpha = 0.45f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = rowBg,
                    border = BorderStroke(1.dp, rowBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("link_os_matrix_row_${feature.id}")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${feature.featureName} · ${feature.category}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (feature.isGrantedReady) grantedColor else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = tierColor.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, tierColor.copy(alpha = 0.48f))
                            ) {
                                Text(
                                    text = if (feature.isGrantedReady) "Ready · ${feature.tier.badgeLabel}" else feature.tier.badgeLabel,
                                    style = MonoTextStyle,
                                    color = tierColor,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = feature.currentBehavior,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (feature.isGrantedReady) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        Text(
                            text = feature.versionMatrix,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                        )
                    }
                }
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
    var isDraggingBright by remember { mutableStateOf(false) }
    var localBright by remember { mutableFloatStateOf(state.brightness.toFloat()) }
    androidx.compose.runtime.LaunchedEffect(state.brightness, isDraggingBright) {
        if (!isDraggingBright) {
            localBright = state.brightness.toFloat()
        }
    }
    val pct = ((localBright / 255f) * 100f).roundToInt().coerceIn(0, 100)

    CollapsibleLinkCard(
        title = stringResource(R.string.link_brightness_label),
        icon = Icons.Filled.BrightnessHigh,
        testTag = "link_quick_card_brightness",
        initiallyExpanded = true,
        collapsedSummary = "$pct% • ${if (state.autoBrightness) stringResource(R.string.label_auto) else stringResource(R.string.label_manual)}",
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
            onValueChange = {
                isDraggingBright = true
                localBright = it
            },
            onValueChangeFinished = {
                isDraggingBright = false
                onSetBrightness(localBright.roundToInt())
            },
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
    onTakeRemoteScreenshot: () -> Unit,
    onLockRemoteScreen: () -> Unit
) {
    MachinedCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionHeader(
                title = "Quick Actions",
                icon = Icons.Filled.CenterFocusStrong
            )

            // Remote Screenshot & Lock Screen quick actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DockCompactTonalButton(
                    onClick = onTakeRemoteScreenshot,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("link_quick_screenshot_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.CenterFocusStrong,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Screenshot",
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                DockCompactOutlinedButton(
                    onClick = onLockRemoteScreen,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("link_quick_lock_screen_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ScreenLockPortrait,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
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
        collapsedSummary = if (clipboardAllowedForTarget) "Push • Pull" else "Revoked in Devices",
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
                        text = "Clipboard copy & paste is revoked for this device. Re-enable it in Devices.",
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
                DockCompactTonalButton(
                    onClick = onPushClipboard,
                    enabled = clipboardAllowedForTarget,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("link_clipboard_push_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentPaste,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Push Clipboard",
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                DockCompactOutlinedButton(
                    onClick = onPullClipboard,
                    enabled = clipboardAllowedForTarget,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("link_clipboard_pull_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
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

@Composable
internal fun LinkOpenUrlCard(
    onOpenUrlOnTarget: (String) -> Unit,
    onOpenUrlOnTargetWithResult: ((String, () -> Unit) -> Unit)? = null
) {
    var urlDraft by rememberSaveable { mutableStateOf("") }
    val submitUrl = {
        val candidate = urlDraft.trim()
        if (candidate.isNotBlank()) {
            if (onOpenUrlOnTargetWithResult != null) {
                onOpenUrlOnTargetWithResult(candidate) { urlDraft = "" }
            } else {
                onOpenUrlOnTarget(candidate)
            }
        }
    }

    CollapsibleLinkCard(
        title = "Open URL on Target Browser",
        icon = Icons.Filled.Language,
        testTag = "link_card_open_url",
        initiallyExpanded = false,
        collapsedSummary = "Launch web link"
    ) {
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
                    onSend = { submitUrl() }
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("link_quick_url_input")
            )
            Button(
                onClick = { submitUrl() },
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
}
