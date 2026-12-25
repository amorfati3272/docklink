package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Interactive Step 6 content inside the Startup Guide:
 * Lets users pick the other devices and apps/services they use so DockLink can automatically
 * tailor enabled desktop modules and remote modes (with full manual re-enable anytime).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StartupGuideSetupStepContent(
    selectedDevices: Set<String>,
    selectedServices: Set<String>,
    appliedMessage: String?,
    onToggleDevice: (String) -> Unit,
    onToggleService: (String) -> Unit,
    onApplyNow: () -> Unit,
    fgColor: Color,
    mutedFgColor: Color,
    surfaceBg: Color
) {
    val usesDesktop = hasDesktopSelection(selectedDevices, selectedServices)
    val hasAnySelection = selectedDevices.isNotEmpty() || selectedServices.isNotEmpty()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "What devices do you use besides this device?",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = fgColor
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            STARTUP_DEVICE_OPTIONS.forEach { option ->
                val selected = option.id in selectedDevices
                FilterChip(
                    selected = selected,
                    onClick = { onToggleDevice(option.id) },
                    leadingIcon = if (selected) {
                        {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else null,
                    label = { Text(option.label, maxLines = 1, softWrap = false) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = surfaceBg,
                        labelColor = fgColor,
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("startup_guide_device_${option.id}")
                )
            }
        }

        Text(
            text = "Which apps & services do you use?",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = fgColor
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            STARTUP_SERVICE_OPTIONS.forEach { option ->
                val selected = option.id in selectedServices
                FilterChip(
                    selected = selected,
                    onClick = { onToggleService(option.id) },
                    leadingIcon = if (selected) {
                        {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else null,
                    label = { Text(option.label, maxLines = 1, softWrap = false) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = surfaceBg,
                        labelColor = fgColor,
                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondaryContainer
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("startup_guide_service_${option.id}")
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = surfaceBg,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val previewText = when {
                    !hasAnySelection ->
                        "Select your devices and services above, or tap Got it to keep all defaults."
                    !usesDesktop ->
                        "No desktop PC selected — desktop-bound apps & modes (Moonlight, Steam Link, RDP, VNC, RustDesk) will be automatically disabled to keep DockLink streamlined. You can re-enable any of them anytime in Hub or Settings."
                    else ->
                        "Desktop workflow detected — Stream & Hub will enable your selected remote desktop engines and network services. You can customize or re-enable any module anytime."
                }
                Text(
                    text = appliedMessage ?: previewText,
                    style = MaterialTheme.typography.bodySmall,
                    color = mutedFgColor
                )
                if (hasAnySelection) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalButton(
                            onClick = onApplyNow,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("startup_guide_apply_setup_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Apply Setup", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }
}
