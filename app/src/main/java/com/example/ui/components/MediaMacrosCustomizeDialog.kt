package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.model.MediaMacroActionType
import com.example.core.model.MediaRemoteMacro
import com.example.ui.theme.MonoTextStyle

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MediaMacrosCustomizeDialog(
    macros: List<MediaRemoteMacro>,
    isBluetoothHid: Boolean = false,
    onAddMacro: (label: String, actionType: MediaMacroActionType, payload: String) -> Unit,
    onUpdateMacro: (id: String, label: String, actionType: MediaMacroActionType, payload: String) -> Unit,
    onDeleteMacro: (String) -> Unit,
    onResetDefaults: () -> Unit,
    onDismiss: () -> Unit
) {
    val defaultType = if (isBluetoothHid) MediaMacroActionType.MEDIA_KEY else MediaMacroActionType.LAUNCH_APP
    val defaultPayload = if (isBluetoothHid) MediaRemoteMacro.KEY_PRESETS.first().first else ""
    var editingId by remember { mutableStateOf<String?>(null) }
    var labelInput by remember { mutableStateOf("") }
    var actionType by remember(isBluetoothHid) { mutableStateOf(defaultType) }
    var payloadInput by remember(isBluetoothHid) { mutableStateOf(defaultPayload) }

    fun clearForm() {
        editingId = null
        labelInput = ""
        actionType = defaultType
        payloadInput = defaultPayload
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.media_macros_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (isBluetoothHid) {
                        "Bluetooth mode supports Media Key macros (CC, Rewind, Fast Fwd, Menu, Search, Power). App & URL launchers appear in Wireless ADB mode."
                    } else {
                        stringResource(R.string.media_macros_subtitle)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // 1. Quick 1-Tap TV & Media Presets
                Text(
                    text = stringResource(R.string.media_macros_quick_presets),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                val visibleTemplates = remember(isBluetoothHid) {
                    if (isBluetoothHid) {
                        MediaRemoteMacro.PRESET_TEMPLATES.filter { it.actionType == MediaMacroActionType.MEDIA_KEY }
                    } else {
                        MediaRemoteMacro.PRESET_TEMPLATES
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    visibleTemplates.forEach { tpl ->
                        val exists = macros.any {
                            it.label.equals(tpl.label, ignoreCase = true) && it.actionType == tpl.actionType
                        }
                        FilterChip(
                            selected = exists,
                            onClick = {
                                if (!exists) {
                                    onAddMacro(tpl.label, tpl.actionType, tpl.payload)
                                }
                            },
                            leadingIcon = if (exists) {
                                { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else {
                                { Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            },
                            label = { Text(tpl.label, maxLines = 1, softWrap = false) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("media_preset_${tpl.id}")
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // 2. Saved Macros List (with Edit / Rename + Delete)
                Text(
                    text = stringResource(R.string.media_macros_saved, macros.size),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                if (macros.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        macros.forEach { macro ->
                            Surface(
                                color = if (editingId == macro.id) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                else MaterialTheme.colorScheme.surfaceContainer,
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(
                                    1.dp,
                                    if (editingId == macro.id) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = macro.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val modeTag = if (macro.actionType == MediaMacroActionType.MEDIA_KEY) "BT+ADB" else "ADB"
                                        Text(
                                            text = "$modeTag • ${macro.actionType.label} • ${macro.summary()}",
                                            style = MonoTextStyle,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            editingId = macro.id
                                            labelInput = macro.label
                                            actionType = macro.actionType
                                            payloadInput = macro.payload
                                        },
                                        modifier = Modifier.testTag("edit_media_macro_${macro.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Edit,
                                            contentDescription = "Edit macro ${macro.label}",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            if (editingId == macro.id) clearForm()
                                            onDeleteMacro(macro.id)
                                        },
                                        modifier = Modifier.testTag("delete_media_macro_${macro.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = "Delete macro ${macro.label}",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        text = stringResource(R.string.media_macros_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // 3. Add / Edit Custom Macro Form
                Text(
                    text = stringResource(
                        if (editingId != null) R.string.media_macros_edit_title else R.string.media_macros_add_title
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                OutlinedTextField(
                    value = labelInput,
                    onValueChange = { labelInput = it.take(18) },
                    label = { Text(stringResource(R.string.media_macros_label_hint)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("media_macro_label_input")
                )

                val availableTypes = if (isBluetoothHid) {
                    listOf(MediaMacroActionType.MEDIA_KEY)
                } else {
                    MediaMacroActionType.entries
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    availableTypes.forEach { type ->
                        FilterChip(
                            selected = actionType == type,
                            onClick = {
                                if (actionType != type) {
                                    actionType = type
                                    payloadInput = if (type == MediaMacroActionType.MEDIA_KEY) {
                                        MediaRemoteMacro.KEY_PRESETS.first().first
                                    } else {
                                        ""
                                    }
                                }
                            },
                            label = { Text(type.label, maxLines = 1, softWrap = false) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("media_macro_type_${type.id}")
                        )
                    }
                }

                when (actionType) {
                    MediaMacroActionType.MEDIA_KEY -> {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MediaRemoteMacro.KEY_PRESETS.forEach { (keyId, keyLabel) ->
                                FilterChip(
                                    selected = payloadInput == keyId,
                                    onClick = {
                                        payloadInput = keyId
                                        if (labelInput.isBlank()) {
                                            labelInput = keyLabel.substringBefore(" (").take(14)
                                        }
                                    },
                                    label = { Text(keyLabel, maxLines = 1, softWrap = false) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("media_key_opt_${keyId.lowercase()}")
                                )
                            }
                        }
                    }

                    MediaMacroActionType.LAUNCH_APP -> {
                        OutlinedTextField(
                            value = payloadInput,
                            onValueChange = { payloadInput = it.take(180) },
                            label = { Text(stringResource(R.string.media_macros_pkg_hint)) },
                            singleLine = true,
                            textStyle = MonoTextStyle,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("media_macro_payload_input")
                        )
                    }

                    MediaMacroActionType.OPEN_URL -> {
                        OutlinedTextField(
                            value = payloadInput,
                            onValueChange = { payloadInput = it.take(180) },
                            label = { Text(stringResource(R.string.media_macros_url_hint)) },
                            singleLine = true,
                            textStyle = MonoTextStyle,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("media_macro_payload_input")
                        )
                    }
                }

                val canSave = labelInput.trim().isNotBlank() && payloadInput.trim().isNotBlank()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (editingId != null) {
                        OutlinedButton(
                            onClick = { clearForm() },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("media_macro_cancel_edit_btn")
                        ) {
                            Text(stringResource(R.string.action_cancel))
                        }
                    }
                    Button(
                        onClick = {
                            val cleanLabel = labelInput.trim()
                            val cleanPayload = payloadInput.trim()
                            val targetId = editingId
                            if (targetId != null) {
                                onUpdateMacro(targetId, cleanLabel, actionType, cleanPayload)
                            } else {
                                onAddMacro(cleanLabel, actionType, cleanPayload)
                            }
                            clearForm()
                        },
                        enabled = canSave,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("media_macro_save_confirm_btn")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(
                                if (editingId != null) R.string.media_macros_update_btn else R.string.media_macros_save_btn
                            )
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.testTag("media_macros_done_btn")
            ) {
                Text(stringResource(R.string.action_close))
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    onResetDefaults()
                    clearForm()
                },
                modifier = Modifier.testTag("media_macros_reset_btn")
            ) {
                Text(stringResource(R.string.action_reset))
            }
        }
    )
}
