package com.example.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import com.example.ui.icons.filled.Computer
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.remotedesktop.HostVolumeState
import com.example.core.remotedesktop.RemoteHostOs
import com.example.ui.icons.automirrored.filled.VolumeOff
import com.example.ui.icons.automirrored.filled.VolumeUp
import com.example.ui.theme.MonoTextStyle

/**
 * Compact DDC/CI-style host volume & mute strip shown across all embedded remote desktop modes
 * (Moonlight, VNC, RDP, Steam Link, RustDesk, Xpra, Selkies, NoMachine, Deskflow).
 */
@Composable
fun RemoteHostVolumeStrip(
    state: HostVolumeState,
    onCycleOs: (RemoteHostOs) -> Unit,
    onSetVolume: (Int) -> Unit,
    onToggleMute: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pct = state.volumePct.coerceIn(0, 100)
    val effectiveOsLabel = if (state.selectedOs == RemoteHostOs.AUTO && state.detectedOs != null) {
        stringResource(R.string.rd_vol_os_auto_detected, state.detectedOs!!.label)
    } else {
        state.selectedOs.label
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = state.isMuted || pct > 0,
                onClick = onToggleMute,
                leadingIcon = {
                    Icon(
                        imageVector = if (state.isMuted || pct == 0) {
                            Icons.AutoMirrored.Filled.VolumeOff
                        } else {
                            Icons.AutoMirrored.Filled.VolumeUp
                        },
                        contentDescription = stringResource(
                            if (state.isMuted) R.string.cd_rd_vol_unmute else R.string.cd_rd_vol_mute
                        ),
                        modifier = Modifier.size(14.dp)
                    )
                },
                label = {
                    Text(
                        text = if (state.isMuted) {
                            stringResource(R.string.rd_vol_muted)
                        } else {
                            "$pct%"
                        },
                        style = MonoTextStyle,
                        maxLines = 1,
                        softWrap = false
                    )
                },
                modifier = Modifier.testTag("rd_vol_current")
            )
            FilterChip(
                selected = false,
                enabled = pct > 0,
                onClick = { onSetVolume((pct - 10).coerceIn(0, 100)) },
                label = {
                    Text(
                        text = "-10%",
                        style = MonoTextStyle,
                        maxLines = 1,
                        softWrap = false
                    )
                },
                modifier = Modifier.testTag("rd_vol_dec")
            )
            FilterChip(
                selected = false,
                enabled = pct < 100,
                onClick = { onSetVolume((pct + 10).coerceIn(0, 100)) },
                label = {
                    Text(
                        text = "+10%",
                        style = MonoTextStyle,
                        maxLines = 1,
                        softWrap = false
                    )
                },
                modifier = Modifier.testTag("rd_vol_inc")
            )
            ChipGroupSeparator()
            listOf(25, 50, 75, 100).forEach { preset ->
                FilterChip(
                    selected = !state.isMuted && pct == preset,
                    onClick = { onSetVolume(preset) },
                    label = {
                        Text(
                            text = "$preset%",
                            style = MonoTextStyle,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = Modifier.testTag("rd_vol_pct_$preset")
                )
            }
            ChipGroupSeparator()
            FilterChip(
                selected = state.selectedOs != RemoteHostOs.AUTO,
                onClick = { onCycleOs(state.selectedOs.next()) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Computer,
                        contentDescription = stringResource(R.string.cd_rd_vol_os_cycle),
                        modifier = Modifier.size(14.dp)
                    )
                },
                label = {
                    Text(
                        text = effectiveOsLabel,
                        style = MonoTextStyle,
                        maxLines = 1,
                        softWrap = false
                    )
                },
                modifier = Modifier.testTag("rd_vol_os_cycle")
            )
            FilterChip(
                selected = false,
                enabled = !state.isSyncing,
                onClick = onRefresh,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = stringResource(R.string.cd_rd_vol_refresh),
                        modifier = Modifier.size(14.dp)
                    )
                },
                label = {
                    Text(
                        text = stringResource(R.string.rd_vol_sync),
                        style = MonoTextStyle,
                        maxLines = 1,
                        softWrap = false
                    )
                },
                modifier = Modifier.testTag("rd_vol_refresh")
            )
        }

        val statusText = state.error ?: state.statusDetail
        if (statusText.isNotBlank()) {
            val statusColor = if (state.error != null) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
            Text(
                text = if (state.transportLabel.isNotBlank() && state.error == null) {
                    "${state.transportLabel} · $statusText"
                } else {
                    statusText
                },
                style = MaterialTheme.typography.labelSmall,
                color = statusColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}
