package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.network.DiscoveredRemoteHost
import com.example.ui.icons.filled.Computer
import com.example.ui.theme.MonoTextStyle

/**
 * Compact "Find Host" chip placed inside embedded remote desktop action rows so users can
 * scan the local network instead of typing IP addresses manually.
 */
@Composable
internal fun FindHostActionChip(
    isScanning: Boolean,
    onScan: () -> Unit,
    testTag: String,
    label: String = stringResource(R.string.action_find_host)
) {
    FilterChip(
        selected = isScanning,
        enabled = !isScanning,
        onClick = onScan,
        leadingIcon = {
            if (isScanning) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = stringResource(R.string.action_find_host),
                    modifier = Modifier.size(15.dp)
                )
            }
        },
        label = {
            Text(
                text = if (isScanning) stringResource(R.string.action_scanning) else label,
                style = MonoTextStyle,
                maxLines = 1,
                softWrap = false
            )
        },
        modifier = Modifier.testTag(testTag)
    )
}

/**
 * Compact "+ Host" chip revealed directly next to [FindHostActionChip] once the user taps
 * Find Host so manual host entry stays tucked behind discovery until needed.
 */
@Composable
internal fun AddHostActionChip(
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    label: String = stringResource(R.string.moonlight_host_short_label)
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        leadingIcon = {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = label,
                modifier = Modifier.size(15.dp)
            )
        },
        label = {
            Text(
                text = label,
                style = MonoTextStyle,
                maxLines = 1,
                softWrap = false
            )
        },
        modifier = Modifier.testTag(testTag)
    )
}

/**
 * Inline discovered LAN host chips emitted directly inside the caller's Row right next to
 * [FindHostActionChip] so finding hosts never opens an extra vertical row or shifts the layout.
 */
@Composable
internal fun InlineDiscoveredHostChips(
    hosts: List<DiscoveredRemoteHost>,
    activeHost: String,
    onSelectHost: (DiscoveredRemoteHost) -> Unit,
    testTagPrefix: String
) {
    hosts.forEach { host ->
        val isSelected = activeHost.isNotBlank() &&
            activeHost.trim().equals(host.hostAddress.trim(), ignoreCase = true)
        FilterChip(
            selected = isSelected,
            onClick = { onSelectHost(host) },
            leadingIcon = {
                Icon(
                    imageVector = if (isSelected) Icons.Filled.Check else Icons.Filled.Computer,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp)
                )
            },
            label = {
                Text(
                    text = host.chipLabel(),
                    style = MonoTextStyle,
                    maxLines = 1,
                    softWrap = false
                )
            },
            modifier = Modifier.testTag("${testTagPrefix}_${host.hostAddress.replace('.', '_')}")
        )
    }
}

/**
 * Scrollable row of discovered LAN hosts shown directly beneath the embedded remote desktop
 * controls whenever a scan finds one or more reachable servers.
 */
@Composable
internal fun DiscoveredHostsStrip(
    hosts: List<DiscoveredRemoteHost>,
    activeHost: String,
    onSelectHost: (DiscoveredRemoteHost) -> Unit,
    testTagPrefix: String,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = hosts.isNotEmpty(),
        enter = DockMotion.rowEnter,
        exit = DockMotion.rowExit,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            InlineDiscoveredHostChips(
                hosts = hosts,
                activeHost = activeHost,
                onSelectHost = onSelectHost,
                testTagPrefix = testTagPrefix
            )
        }
    }
}
