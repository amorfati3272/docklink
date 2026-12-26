package com.example.ui.components.settings

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.DockSettings
import com.example.ui.components.MachinedCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SettingToggleChip
import com.example.ui.components.SettingToggleChipFlow
import com.example.ui.components.ToggleChipSpec
import com.example.ui.icons.filled.DeleteSweep
import com.example.ui.icons.filled.Security
import com.example.ui.icons.filled.VpnKey
import com.example.ui.theme.MonoTextStyle

/**
 * Privacy & Security card — centralizes DockLink Telemetry sharing/sync switches,
 * explained Remote Access & Safety permissions, ADB RSA Key Fingerprint, and Trusted Peer reset.
 */
@Composable
internal fun SettingsPrivacySecurityCard(
    settings: DockSettings,
    adbKeyFingerprint: String,
    trustedPeerCount: Int = 0,
    tlsPinCount: Int = 0,
    onSetShareTelemetryWithPeers: (Boolean) -> Unit,
    onSetBackgroundTelemetryEnabled: (Boolean) -> Unit,
    onSetAllowRemoteAdbShell: (Boolean) -> Unit,
    onSetAllowDestructiveLinkOps: (Boolean) -> Unit,
    onClearTrustedLinkPeers: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val totalTrustEntries = trustedPeerCount + tlsPinCount
    MachinedCard(borderColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f)) {
        SectionHeader(
            title = "Privacy & Security",
            icon = Icons.Filled.Security
        )
        Spacer(Modifier.height(10.dp))

        Text(
            text = "DockLink Telemetry",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "Control whether this device shares battery and network status with trusted peers or syncs on the schedule set in Power.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        SettingToggleChipFlow(
            items = listOf(
                ToggleChipSpec(
                    label = "Share Telemetry with Peers",
                    selected = settings.shareTelemetryWithPeers,
                    onToggle = onSetShareTelemetryWithPeers,
                    testTag = "settings_share_telemetry_switch"
                ),
                ToggleChipSpec(
                    label = "Background Sync",
                    selected = settings.backgroundTelemetryEnabled,
                    onToggle = onSetBackgroundTelemetryEnabled,
                    testTag = "settings_bg_telemetry_switch"
                )
            )
        )

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(10.dp))

        Text(
            text = "Remote Access & Safety",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))

        // Clear plain-language explanations for both safety gates
        SafetyPermissionBlock(
            label = "Remote ADB Shell (Web Hub)",
            explanation = "Lets authenticated browser/PIN clients on the Web Hub execute arbitrary ADB shell commands on connected devices. Off by default to prevent remote command execution over your LAN.",
            selected = settings.allowRemoteAdbShell,
            onToggle = onSetAllowRemoteAdbShell,
            testTag = "settings_allow_remote_adb_shell"
        )
        Spacer(Modifier.height(8.dp))
        SafetyPermissionBlock(
            label = "Destructive Link Ops (Reboot/Uninstall)",
            explanation = "Unlocks power-off, reboot, bootloader, and remote app uninstall actions inside Link & Hub. Off by default to prevent accidental data loss or device lockouts.",
            selected = settings.allowDestructiveLinkOps,
            onToggle = onSetAllowDestructiveLinkOps,
            testTag = "settings_allow_destructive_link_ops"
        )

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(10.dp))

        Text(
            text = "Device Identity & Trust",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        Surface(
            onClick = {
                if (adbKeyFingerprint.isNotBlank()) {
                    val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("ADB Key Fingerprint", adbKeyFingerprint))
                    android.widget.Toast.makeText(context, "ADB fingerprint copied", android.widget.Toast.LENGTH_SHORT).show()
                }
            },
            enabled = adbKeyFingerprint.isNotBlank(),
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("settings_copy_adb_key_btn")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.VpnKey,
                    contentDescription = "Copy ADB key fingerprint",
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "ADB Key: ${adbKeyFingerprint.ifBlank { "Generating..." }}",
                    style = MonoTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "$trustedPeerCount trusted peer(s) · $tlsPinCount pinned TLS cert(s)",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        OutlinedButton(
            onClick = onClearTrustedLinkPeers,
            enabled = totalTrustEntries > 0,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("settings_clear_trusted_peers_btn")
        ) {
            Icon(
                imageVector = Icons.Filled.DeleteSweep,
                contentDescription = null,
                modifier = Modifier.size(17.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (totalTrustEntries > 0) "Clear Trusted Peers ($totalTrustEntries)" else "No Trusted Peers Saved",
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SafetyPermissionBlock(
    label: String,
    explanation: String,
    selected: Boolean,
    onToggle: (Boolean) -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SettingToggleChip(
                label = label,
                selected = selected,
                onToggle = onToggle,
                testTag = testTag
            )
            Text(
                text = explanation,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
