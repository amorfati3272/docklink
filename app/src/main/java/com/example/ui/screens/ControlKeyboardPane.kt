package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.DockKeyboardMode
import com.example.ui.components.DockMotion
import com.example.ui.components.ImeSetupDialog
import com.example.ui.components.KeypadInputSystem
import com.example.ui.components.MechKeycapTheme
import com.example.ui.components.MechSwitchSound
import com.example.ui.components.MechanicalKeyboardDeck
import com.example.ui.components.MechanicalKeyboardTunePanel
import com.example.ui.components.RemoteKeyboardDeck
import com.example.ui.components.T9Language
import com.example.ui.components.loadKeypadInputSystem
import com.example.ui.components.saveKeypadInputSystem
import com.example.ui.theme.MonoTextStyle

@Composable
internal fun ControlKeyboardPane(
    isBluetoothHid: Boolean,
    keyboardMechanicalMode: Boolean,
    keyboardT9Mode: Boolean,
    onSelectKeyboardMode: ((DockKeyboardMode) -> Unit)? = null,
    t9Language: T9Language = T9Language.EN,
    onSelectT9Language: ((T9Language) -> Unit)? = null,
    keyboardTuneExpanded: Boolean,
    mechSwitchSound: MechSwitchSound,
    onSelectSound: (MechSwitchSound) -> Unit,
    mechKeycapTheme: MechKeycapTheme,
    onSelectTheme: (MechKeycapTheme) -> Unit,
    showModifiers: Boolean,
    onToggleShowModifiers: (Boolean) -> Unit,
    onSendKey: (hidUsage: Byte?, hidMods: Byte, adbKeyCode: Int?) -> Unit,
    onSendText: (String) -> Unit,
    onRequestLandscape: () -> Unit,
    onSwitchToLive: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var keypadInputSystem by remember { mutableStateOf(loadKeypadInputSystem(context)) }
    var showImeSetupDialog by remember { mutableStateOf(false) }

    if (showImeSetupDialog) {
        ImeSetupDialog(
            onDismiss = { showImeSetupDialog = false },
            onSoundChanged = onSelectSound,
            onThemeChanged = onSelectTheme,
            onLanguageChanged = onSelectT9Language,
            onKeypadSystemChanged = { next ->
                keypadInputSystem = next
                saveKeypadInputSystem(context, next)
            }
        )
    }

    val activeMode = when {
        !keyboardMechanicalMode -> DockKeyboardMode.LIVE
        keyboardT9Mode -> DockKeyboardMode.T9
        else -> DockKeyboardMode.MECHANICAL
    }
    Column(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = keyboardTuneExpanded,
            enter = DockMotion.panelEnter,
            exit = DockMotion.panelExit
        ) {
            if (keyboardMechanicalMode) {
                MechanicalKeyboardTunePanel(
                    switchSound = mechSwitchSound,
                    onSelectSound = onSelectSound,
                    keycapTheme = mechKeycapTheme,
                    onSelectTheme = onSelectTheme,
                    showModifiers = showModifiers,
                    onToggleShowModifiers = onToggleShowModifiers,
                    activeKeyboardMode = activeMode,
                    onSelectKeyboardMode = onSelectKeyboardMode,
                    t9Language = t9Language,
                    onSelectT9Language = onSelectT9Language,
                    keypadInputSystem = keypadInputSystem,
                    onSelectKeypadInputSystem = { next ->
                        keypadInputSystem = next
                        saveKeypadInputSystem(context, next)
                    },
                    onOpenImeSetup = { showImeSetupDialog = true }
                )
            } else {
                LiveKeyboardTunePanel(
                    showModifiers = showModifiers,
                    onToggleShowModifiers = onToggleShowModifiers,
                    activeKeyboardMode = activeMode,
                    onSelectKeyboardMode = onSelectKeyboardMode
                )
            }
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (keyboardMechanicalMode) {
                MechanicalKeyboardDeck(
                    isBluetoothHid = isBluetoothHid,
                    onSendKey = onSendKey,
                    onSendText = onSendText,
                    onRequestLandscape = onRequestLandscape,
                    onSwitchToLive = onSwitchToLive,
                    initialT9Mode = keyboardT9Mode,
                    t9Language = t9Language,
                    onT9LanguageChange = onSelectT9Language,
                    switchSound = mechSwitchSound,
                    onSwitchSoundChange = onSelectSound,
                    keycapTheme = mechKeycapTheme,
                    onKeycapThemeChange = onSelectTheme,
                    keypadInputSystem = keypadInputSystem,
                    onKeypadInputSystemChange = { next ->
                        keypadInputSystem = next
                        saveKeypadInputSystem(context, next)
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                RemoteKeyboardDeck(
                    isBluetoothHid = isBluetoothHid,
                    showModifiers = showModifiers,
                    onToggleShowModifiers = onToggleShowModifiers,
                    stageMode = true,
                    onSendText = onSendText,
                    onSendKey = onSendKey
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LiveKeyboardTunePanel(
    showModifiers: Boolean,
    onToggleShowModifiers: (Boolean) -> Unit,
    activeKeyboardMode: DockKeyboardMode,
    onSelectKeyboardMode: ((DockKeyboardMode) -> Unit)?
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("live_keyboard_tune_panel")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.tune_live_keyboard_title),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 8.dp)
                )
                FilterChip(
                    selected = showModifiers,
                    onClick = { onToggleShowModifiers(!showModifiers) },
                    label = {
                        Text(
                            text = stringResource(
                                if (showModifiers) R.string.tune_os_mod_bar_on else R.string.tune_os_mod_bar_off
                            ),
                            style = MonoTextStyle.copy(fontSize = 11.sp),
                            maxLines = 1
                        )
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("live_tune_modifiers_chip")
                )
            }
            if (onSelectKeyboardMode != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.kbd_label),
                        style = MonoTextStyle.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(42.dp)
                    )
                    DockKeyboardMode.entries.forEach { mode ->
                        val modeLabel = when (mode) {
                            DockKeyboardMode.LIVE -> stringResource(R.string.control_mode_live)
                            DockKeyboardMode.MECHANICAL -> stringResource(R.string.control_mode_mechanical)
                            DockKeyboardMode.T9 -> stringResource(R.string.control_mode_t9)
                        }
                        FilterChip(
                            selected = activeKeyboardMode == mode,
                            onClick = { onSelectKeyboardMode(mode) },
                            label = {
                                Text(
                                    text = modeLabel,
                                    style = MonoTextStyle.copy(fontSize = 11.sp),
                                    maxLines = 1
                                )
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("live_tune_kbd_${mode.name.lowercase()}")
                        )
                    }
                }
            }
        }
    }
}
