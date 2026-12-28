package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.ui.theme.MonoTextStyle

private enum class ImeInstallStatus {
    ACTIVE,
    ENABLED,
    NOT_ENABLED
}

private fun queryDockLinkImeStatus(context: Context): ImeInstallStatus {
    val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        ?: return ImeInstallStatus.NOT_ENABLED
    val expectedId = "${context.packageName}/com.example.ime.DockLinkInputMethodService"
    val isEnabled = imm.enabledInputMethodList.any {
        it.id == expectedId || it.serviceName == "com.example.ime.DockLinkInputMethodService"
    }
    if (!isEnabled) return ImeInstallStatus.NOT_ENABLED
    val defaultIme = runCatching {
        Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
    }.getOrNull()
    return if (defaultIme == expectedId || defaultIme?.contains("DockLinkInputMethodService") == true) {
        ImeInstallStatus.ACTIVE
    } else {
        ImeInstallStatus.ENABLED
    }
}

/**
 * In-app setup, live customization, and sandbox dialog for the DockLink system IME keyboard.
 * All settings persist in the shared preferences file read directly by DockLinkInputMethodService.
 */
@Composable
fun ImeSetupDialog(
    onDismiss: () -> Unit,
    onSoundChanged: ((MechSwitchSound) -> Unit)? = null,
    onThemeChanged: ((MechKeycapTheme) -> Unit)? = null,
    onLanguageChanged: ((T9Language) -> Unit)? = null,
    onKeypadSystemChanged: ((KeypadInputSystem) -> Unit)? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var status by remember { mutableStateOf(queryDockLinkImeStatus(context)) }
    var imeMode by remember { mutableStateOf(loadImeKeyboardMode(context)) }
    var imeSize by remember { mutableStateOf(loadImeKeyboardSize(context)) }
    var keypadSystem by remember { mutableStateOf(loadKeypadInputSystem(context)) }
    var language by remember { mutableStateOf(loadT9Language(context)) }
    var secondaryLanguage by remember { mutableStateOf(loadT9SecondaryLanguage(context)) }
    var switchSound by remember { mutableStateOf(loadMechSwitchSound(context)) }
    var keycapTheme by remember { mutableStateOf(loadMechKeycapTheme(context)) }
    var showNumberRow by remember { mutableStateOf(loadImeNumberRow(context)) }
    var hapticsEnabled by remember { mutableStateOf(loadImeHapticsEnabled(context)) }
    var showCursorBar by remember { mutableStateOf(loadImeShowCursorBar(context)) }
    var swipeToWrite by remember { mutableStateOf(loadImeSwipeToWrite(context)) }
    var swipeToControl by remember { mutableStateOf(loadImeSwipeToControl(context)) }
    var swipeCursor by remember { mutableStateOf(loadImeSwipeCursor(context)) }
    var qwertyLayout by remember { mutableStateOf(loadImeQwertyLayout(context)) }
    var handedMode by remember { mutableStateOf(loadImeHandedMode(context)) }
    var autoCapEnabled by remember { mutableStateOf(loadImeAutoCap(context)) }
    var smartPunctuation by remember { mutableStateOf(loadImeSmartPunctuation(context)) }
    var swapStarHash by remember { mutableStateOf(loadImeSwapStarHash(context)) }
    var sandboxText by remember { mutableStateOf("") }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                status = queryDockLinkImeStatus(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val statusText = when (status) {
        ImeInstallStatus.ACTIVE -> stringResource(R.string.ime_status_active)
        ImeInstallStatus.ENABLED -> stringResource(R.string.ime_status_enabled)
        ImeInstallStatus.NOT_ENABLED -> stringResource(R.string.ime_status_disabled)
    }
    val statusColor = when (status) {
        ImeInstallStatus.ACTIVE -> MaterialTheme.colorScheme.primary
        ImeInstallStatus.ENABLED -> MaterialTheme.colorScheme.secondary
        ImeInstallStatus.NOT_ENABLED -> MaterialTheme.colorScheme.error
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.ime_setup_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = statusColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
                    modifier = Modifier.testTag("ime_status_badge")
                ) {
                    Text(
                        text = statusText,
                        style = MonoTextStyle.copy(fontSize = 10.sp),
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.ime_setup_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                )
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("ime_enable_settings_btn")
                    ) {
                        Text(stringResource(R.string.ime_action_enable), maxLines = 1)
                    }
                    FilledTonalButton(
                        onClick = {
                            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                            imm?.showInputMethodPicker()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("ime_switch_picker_btn")
                    ) {
                        Text(stringResource(R.string.ime_action_switch), maxLines = 1)
                    }
                }

                // Layout & Dynamic Size selectors
                Text(
                    text = stringResource(R.string.ime_settings_layout_size),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ImeKeyboardMode.entries.forEach { mode ->
                        val labelRes = when (mode) {
                            ImeKeyboardMode.MECH_QWERTY -> R.string.ime_mode_mech
                            ImeKeyboardMode.KEYPAD_3X4 -> R.string.ime_mode_keypad
                            ImeKeyboardMode.SURETYPE -> R.string.ime_mode_suretype
                        }
                        FilterChip(
                            selected = imeMode == mode,
                            onClick = {
                                imeMode = mode
                                saveImeKeyboardMode(context, mode)
                            },
                            label = { Text(stringResource(labelRes), maxLines = 1) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("ime_dialog_mode_${mode.id}")
                        )
                    }
                    ImeKeyboardSize.entries.forEach { sz ->
                        FilterChip(
                            selected = imeSize == sz,
                            onClick = {
                                imeSize = sz
                                saveImeKeyboardSize(context, sz)
                            },
                            label = { Text(sz.shortLabel, maxLines = 1) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("ime_dialog_size_${sz.id}")
                        )
                    }
                }

                // Keypad system selector
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    KeypadInputSystem.entries.forEach { sys ->
                        FilterChip(
                            selected = keypadSystem == sys,
                            onClick = {
                                keypadSystem = sys
                                saveKeypadInputSystem(context, sys)
                                onKeypadSystemChanged?.invoke(sys)
                            },
                            label = { Text(sys.shortLabel, maxLines = 1) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("ime_dialog_sys_${sys.id}")
                        )
                    }
                }

                // Primary Language (1st priority)
                Text(
                    text = stringResource(R.string.ime_lang_primary),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    T9Language.entries.forEach { lang ->
                        FilterChip(
                            selected = language == lang,
                            onClick = {
                                language = lang
                                saveT9Language(context, lang)
                                if (secondaryLanguage == lang) {
                                    secondaryLanguage = null
                                    saveT9SecondaryLanguage(context, null)
                                }
                                onLanguageChanged?.invoke(lang)
                            },
                            label = { Text("${lang.code} · ${lang.nativeLabel}", maxLines = 1) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("ime_dialog_lang_${lang.code.lowercase()}")
                        )
                    }
                }

                // Secondary Language (2nd priority bilingual combined dictionary)
                Text(
                    text = stringResource(R.string.ime_lang_secondary),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = secondaryLanguage == null,
                        onClick = {
                            secondaryLanguage = null
                            saveT9SecondaryLanguage(context, null)
                        },
                        label = { Text(stringResource(R.string.ime_lang_none), maxLines = 1) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("ime_dialog_lang2_none")
                    )
                    T9Language.entries.filter { it != language }.forEach { lang ->
                        FilterChip(
                            selected = secondaryLanguage == lang,
                            onClick = {
                                secondaryLanguage = lang
                                saveT9SecondaryLanguage(context, lang)
                            },
                            label = { Text("${lang.code} · ${lang.nativeLabel}", maxLines = 1) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("ime_dialog_lang2_${lang.code.lowercase()}")
                        )
                    }
                }

                // Switch sound selector with live preview
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MechSwitchSound.entries.forEach { opt ->
                        val shortLabel = if (opt == MechSwitchSound.OFF) {
                            stringResource(R.string.ime_sound_off)
                        } else {
                            opt.label
                                .removePrefix("MX ")
                                .replace("Buckling Spring", "Spring")
                                .replace("Holy Pandas", "Pandas")
                                .replace("Blue Alps", "Alps")
                        }
                        FilterChip(
                            selected = switchSound == opt,
                            onClick = {
                                switchSound = opt
                                saveMechSwitchSound(context, opt)
                                onSoundChanged?.invoke(opt)
                                MechanicalSoundEngine.play(opt)
                            },
                            label = { Text(shortLabel, maxLines = 1) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("ime_dialog_sound_${opt.name.lowercase()}")
                        )
                    }
                }

                // Theme selector with swatches
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MechKeycapTheme.entries.forEach { opt ->
                        FilterChip(
                            selected = keycapTheme == opt,
                            onClick = {
                                keycapTheme = opt
                                saveMechKeycapTheme(context, opt)
                                onThemeChanged?.invoke(opt)
                            },
                            label = {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (opt == MechKeycapTheme.DOCK) MaterialTheme.colorScheme.primary
                                                else opt.accentFace
                                            )
                                    )
                                    Text(opt.label, maxLines = 1)
                                }
                            },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("ime_dialog_theme_${opt.name.lowercase()}")
                        )
                    }
                }

                // Swipe & Typing toggles
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = swipeToWrite,
                        onClick = {
                            val next = !swipeToWrite
                            swipeToWrite = next
                            saveImeSwipeToWrite(context, next)
                        },
                        label = { Text(stringResource(R.string.ime_swipe_write)) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("ime_dialog_swipe_write")
                    )
                    FilterChip(
                        selected = swipeToControl,
                        onClick = {
                            val next = !swipeToControl
                            swipeToControl = next
                            saveImeSwipeToControl(context, next)
                        },
                        label = { Text(stringResource(R.string.ime_swipe_control)) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("ime_dialog_swipe_control")
                    )
                    FilterChip(
                        selected = swipeCursor,
                        onClick = {
                            val next = !swipeCursor
                            swipeCursor = next
                            saveImeSwipeCursor(context, next)
                        },
                        label = { Text(stringResource(R.string.ime_swipe_cursor)) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("ime_dialog_swipe_cursor")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = showNumberRow,
                        onClick = {
                            val next = !showNumberRow
                            showNumberRow = next
                            saveImeNumberRow(context, next)
                        },
                        label = { Text(stringResource(R.string.ime_number_row)) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("ime_dialog_numrow_chip")
                    )
                    FilterChip(
                        selected = showCursorBar,
                        onClick = {
                            val next = !showCursorBar
                            showCursorBar = next
                            saveImeShowCursorBar(context, next)
                        },
                        label = { Text(stringResource(R.string.ime_cursor_bar)) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("ime_dialog_cursorbar_chip")
                    )
                    FilterChip(
                        selected = hapticsEnabled,
                        onClick = {
                            val next = !hapticsEnabled
                            hapticsEnabled = next
                            saveImeHapticsEnabled(context, next)
                        },
                        label = { Text(stringResource(R.string.ime_haptics)) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("ime_dialog_haptics_chip")
                    )
                }

                // Regional QWERTY layout & One-Handed mode
                Text(
                    text = stringResource(R.string.ime_settings_qwerty_layout),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ImeQwertyLayout.entries.forEach { layout ->
                        val lbl = if (layout == ImeQwertyLayout.AUTO) {
                            stringResource(R.string.ime_layout_auto)
                        } else {
                            layout.shortLabel
                        }
                        FilterChip(
                            selected = qwertyLayout == layout,
                            onClick = {
                                qwertyLayout = layout
                                saveImeQwertyLayout(context, layout)
                            },
                            label = { Text(lbl, maxLines = 1) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("ime_dialog_qwerty_${layout.id}")
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.ime_settings_onehanded),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ImeHandedMode.entries.forEach { hm ->
                        val lbl = when (hm) {
                            ImeHandedMode.FULL -> stringResource(R.string.ime_handed_full)
                            ImeHandedMode.LEFT -> stringResource(R.string.ime_handed_left)
                            ImeHandedMode.RIGHT -> stringResource(R.string.ime_handed_right)
                        }
                        FilterChip(
                            selected = handedMode == hm,
                            onClick = {
                                handedMode = hm
                                saveImeHandedMode(context, hm)
                            },
                            label = { Text(lbl, maxLines = 1) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("ime_dialog_handed_${hm.id}")
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = autoCapEnabled,
                        onClick = {
                            val next = !autoCapEnabled
                            autoCapEnabled = next
                            saveImeAutoCap(context, next)
                        },
                        label = { Text(stringResource(R.string.ime_auto_cap)) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("ime_dialog_autocap_chip")
                    )
                    FilterChip(
                        selected = smartPunctuation,
                        onClick = {
                            val next = !smartPunctuation
                            smartPunctuation = next
                            saveImeSmartPunctuation(context, next)
                        },
                        label = { Text(stringResource(R.string.ime_smart_punct)) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("ime_dialog_smartpunct_chip")
                    )
                    FilterChip(
                        selected = swapStarHash,
                        onClick = {
                            val next = !swapStarHash
                            swapStarHash = next
                            saveImeSwapStarHash(context, next)
                        },
                        label = { Text(stringResource(R.string.ime_swap_star_hash)) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("ime_dialog_swap_starhash_chip")
                    )
                }

                // Built-in test sandbox
                OutlinedTextField(
                    value = sandboxText,
                    onValueChange = { sandboxText = it },
                    label = { Text(stringResource(R.string.ime_test_sandbox_label)) },
                    placeholder = { Text(stringResource(R.string.ime_test_sandbox_placeholder)) },
                    modifier = Modifier.fillMaxWidth().testTag("ime_test_sandbox_input"),
                    maxLines = 3
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp).testTag("ime_setup_close_btn")
            ) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}
