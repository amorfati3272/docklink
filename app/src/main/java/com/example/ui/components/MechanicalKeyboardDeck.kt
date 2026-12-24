package com.example.ui.components

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.hid.BluetoothHidController
import com.example.core.hid.HidKeyMap
import com.example.ui.icons.filled.OrientationSwitch
import com.example.ui.theme.MonoTextStyle
import kotlinx.coroutines.delay
import kotlin.math.exp
import kotlin.math.sin

private enum class PortraitPadMode(val label: String) {
    NUMPAD("Numpad"),
    T9("T9")
}

internal enum class MechLayout(val label: String) {
    COMPACT_75("Compact 75%"),
    CLASSIC_75("Classic 75%"),
    STANDARD_65("Standard 65%"),
    HHKB_60("HHKB 60%"),
    INLINE_75("Inline 75%")
}

internal enum class MechSwitchSound(val label: String, val freqHz: Double, val clicky: Boolean, val heavy: Boolean) {
    OFF("Off", 0.0, false, false),
    MX_BROWN("MX Browns", 480.0, false, false),
    HOLY_PANDA("Holy Pandas", 620.0, false, true),
    ALPACAS("Alpacas", 360.0, false, false),
    MX_BLACK("MX Blacks", 300.0, false, true),
    MX_BLUE("MX Blues", 1650.0, true, false),
    BUCKLING("Buckling Spring", 1980.0, true, true),
    BLUE_ALPS("Blue Alps", 1420.0, true, true)
}

internal enum class MechKeycapTheme(
    val label: String,
    val alphaFace: Color,
    val alphaSkirt: Color,
    val alphaInk: Color,
    val modFace: Color,
    val modSkirt: Color,
    val modInk: Color,
    val accentFace: Color,
    val accentSkirt: Color,
    val accentInk: Color
) {
    BLUSH(
        "Blush",
        Color(0xFFF2ECEB), Color(0xFFCBBDBB), Color(0xFF3E3131),
        Color(0xFF302B2C), Color(0xFF1A1617), Color(0xFFEDE4E3),
        Color(0xFFE4A79A), Color(0xFFB5786C), Color(0xFF281A18)
    ),
    ESPRESSO(
        "Espresso",
        Color(0xFFECE2D4), Color(0xFFC0B19B), Color(0xFF3A2D22),
        Color(0xFF533F2E), Color(0xFF31241A), Color(0xFFF4EBDF),
        Color(0xFFD59B62), Color(0xFFA06B38), Color(0xFF23170D)
    ),
    CLASSIC(
        "Classic",
        Color(0xFFF0F1F3), Color(0xFFC2C6CC), Color(0xFF252930),
        Color(0xFF4B525E), Color(0xFF2E333B), Color(0xFFF4F6F9),
        Color(0xFFD93E3E), Color(0xFF962121), Color(0xFFFFFFFF)
    ),
    OBSIDIAN(
        "Obsidian",
        Color(0xFF31353D), Color(0xFF1B1E24), Color(0xFFE5EAF2),
        Color(0xFF22252B), Color(0xFF121418), Color(0xFFAAB4C4),
        Color(0xFF4F8FF7), Color(0xFF2B59AD), Color(0xFFFFFFFF)
    )
}

private enum class MechKeyRole { ALPHA, MOD, ACCENT }

private data class MechKey(
    val label: String,
    val shiftLabel: String? = null,
    val widthUnits: Float = 1f,
    val hidUsage: Byte? = null,
    val adbKey: Int? = null,
    val role: MechKeyRole = MechKeyRole.ALPHA,
    val modKind: String? = null
)

/** Zero-permission synthesized mechanical switch click/thock player. */
private class MechSwitchAudioPlayer {
    private val sampleRate = 22050
    private val cache = mutableMapOf<MechSwitchSound, ShortArray>()

    private fun synth(sound: MechSwitchSound): ShortArray {
        cache[sound]?.let { return it }
        val durationMs = if (sound.clicky) 26 else 22
        val count = (sampleRate * durationMs) / 1000
        val pcm = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * (if (sound.clicky) 170.0 else 210.0))
            val body = sin(2.0 * Math.PI * sound.freqHz * t) * env
            val click = if (sound.clicky && i < count / 5) {
                sin(2.0 * Math.PI * 3400.0 * t) * exp(-t * 950.0) * 0.75
            } else {
                0.0
            }
            val thock = if (sound.heavy) sin(2.0 * Math.PI * 140.0 * t) * exp(-t * 140.0) * 0.45 else 0.0
            pcm[i] = ((body * 0.65 + click + thock) * 16000.0).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        cache[sound] = pcm
        return pcm
    }

    fun play(sound: MechSwitchSound) {
        if (sound == MechSwitchSound.OFF) return
        val pcm = synth(sound)
        runCatching {
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(pcm, 0, pcm.size)
            track.play()
            track.setNotificationMarkerPosition(pcm.size)
            track.setPlaybackPositionUpdateListener(object : AudioTrack.OnPlaybackPositionUpdateListener {
                override fun onMarkerReached(t: AudioTrack?) {
                    runCatching { t?.release() }
                }
                override fun onPeriodicNotification(t: AudioTrack?) = Unit
            })
        }
    }

    fun release() {
        cache.clear()
    }
}

/**
 * Landscape-only physical 3D-keycap mechanical keyboard mode inspired by Video 1.
 * Includes 5 ANSI layouts, live Caps/Num/Scr LEDs, keycap themes, and synthesized switch sounds.
 */
@Composable
fun MechanicalKeyboardDeck(
    isBluetoothHid: Boolean,
    onSendKey: (hidUsage: Byte?, hidMods: Byte, adbKeyCode: Int?) -> Unit,
    onSendText: ((String) -> Unit)? = null,
    onRequestLandscape: (() -> Unit)? = null,
    onSwitchToLive: (() -> Unit)? = null,
    initialT9Mode: Boolean = false,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val audioPlayer = remember { MechSwitchAudioPlayer() }
    DisposableEffect(Unit) { onDispose { audioPlayer.release() } }

    var portraitPadMode by remember(initialT9Mode) {
        mutableStateOf(if (initialT9Mode) PortraitPadMode.T9 else PortraitPadMode.NUMPAD)
    }
    var layout by remember { mutableStateOf(MechLayout.COMPACT_75) }
    var switchSound by remember { mutableStateOf(MechSwitchSound.MX_BROWN) }
    var theme by remember { mutableStateOf(MechKeycapTheme.BLUSH) }
    var layoutMenuOpen by remember { mutableStateOf(false) }
    var soundMenuOpen by remember { mutableStateOf(false) }
    var themeMenuOpen by remember { mutableStateOf(false) }

    var capsOn by remember { mutableStateOf(false) }
    var numOn by remember { mutableStateOf(true) }
    var scrOn by remember { mutableStateOf(false) }

    var ctrlHeld by remember { mutableStateOf(false) }
    var shiftHeld by remember { mutableStateOf(false) }
    var altHeld by remember { mutableStateOf(false) }
    var metaHeld by remember { mutableStateOf(false) }

    fun currentMods(): Byte {
        var m = 0
        if (ctrlHeld) m = m or BluetoothHidController.MOD_CTRL.toInt()
        if (shiftHeld) m = m or BluetoothHidController.MOD_SHIFT.toInt()
        if (altHeld) m = m or BluetoothHidController.MOD_ALT.toInt()
        if (metaHeld) m = m or BluetoothHidController.MOD_META.toInt()
        return m.toByte()
    }

    fun handleKey(key: MechKey) {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        audioPlayer.play(switchSound)
        when (key.modKind) {
            "CTRL" -> { ctrlHeld = !ctrlHeld; return }
            "SHIFT" -> { shiftHeld = !shiftHeld; return }
            "ALT" -> { altHeld = !altHeld; return }
            "META" -> { metaHeld = !metaHeld; return }
            "CAPS" -> {
                capsOn = !capsOn
                onSendKey(0x39.toByte(), 0, 115)
                return
            }
            "SCR" -> {
                scrOn = !scrOn
                onSendKey(0x47.toByte(), 0, 116)
                return
            }
            "NUM" -> {
                numOn = !numOn
                return
            }
            "FN" -> return
        }
        val mods = currentMods()
        onSendKey(key.hidUsage, mods, key.adbKey)
        if (mods.toInt() != 0) {
            ctrlHeld = false
            shiftHeld = false
            altHeld = false
            metaHeld = false
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isPortrait = maxHeight > maxWidth
        if (isPortrait) {
            val numpadRows = remember {
                listOf(
                    listOf(
                        MechKey("Num", null, 1f, 0x53.toByte(), 143, MechKeyRole.MOD, "NUM"),
                        MechKey("/", null, 1f, 0x54.toByte(), 154, MechKeyRole.MOD),
                        MechKey("*", null, 1f, 0x55.toByte(), 155, MechKeyRole.MOD),
                        MechKey("-", null, 1f, 0x56.toByte(), 156, MechKeyRole.MOD)
                    ),
                    listOf(
                        MechKey("7", "Home", 1f, 0x5F.toByte(), 151),
                        MechKey("8", "↑", 1f, 0x60.toByte(), 152),
                        MechKey("9", "PgUp", 1f, 0x61.toByte(), 153),
                        MechKey("+", null, 1f, 0x57.toByte(), 157, MechKeyRole.MOD)
                    ),
                    listOf(
                        MechKey("4", "←", 1f, 0x5C.toByte(), 148),
                        MechKey("5", null, 1f, 0x5D.toByte(), 149),
                        MechKey("6", "→", 1f, 0x5E.toByte(), 150),
                        MechKey("Bksp", null, 1f, HidKeyMap.KEY_BACKSPACE, 67, MechKeyRole.MOD)
                    ),
                    listOf(
                        MechKey("1", "End", 1f, 0x59.toByte(), 145),
                        MechKey("2", "↓", 1f, 0x5A.toByte(), 146),
                        MechKey("3", "PgDn", 1f, 0x5B.toByte(), 147),
                        MechKey("Enter", null, 1f, 0x58.toByte(), 160, MechKeyRole.ACCENT)
                    ),
                    listOf(
                        MechKey("0", "Ins", 2f, 0x62.toByte(), 144),
                        MechKey(".", "Del", 1f, 0x63.toByte(), 158),
                        MechKey("=", null, 1f, 0x67.toByte(), 161, MechKeyRole.MOD)
                    )
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("mech_keyboard_portrait_numpad"),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth().testTag("mech_keyboard_landscape_gate")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (portraitPadMode == PortraitPadMode.T9) "T9 Keypad" else "Mechanical Numpad",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                LockLed("NUM", numOn)
                                LockLed("CAPS", capsOn)
                            }
                        }
                        // All 5 portrait controls kept identical in size (no %75 layout chip in portrait)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                onClick = {
                                    portraitPadMode = PortraitPadMode.NUMPAD
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (portraitPadMode == PortraitPadMode.NUMPAD) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (portraitPadMode == PortraitPadMode.NUMPAD) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    }
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("mech_portrait_numpad_btn")
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 2.dp)) {
                                    Text(
                                        text = "Num",
                                        style = MonoTextStyle.copy(fontSize = 10.sp),
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (portraitPadMode == PortraitPadMode.NUMPAD) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        maxLines = 1
                                    )
                                }
                            }
                            Surface(
                                onClick = {
                                    portraitPadMode = PortraitPadMode.T9
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (portraitPadMode == PortraitPadMode.T9) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (portraitPadMode == PortraitPadMode.T9) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    }
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("mech_portrait_t9_btn")
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 2.dp)) {
                                    Text(
                                        text = "T9",
                                        style = MonoTextStyle.copy(fontSize = 10.sp),
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (portraitPadMode == PortraitPadMode.T9) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        maxLines = 1
                                    )
                                }
                            }
                            Box(modifier = Modifier.weight(1f)) {
                                val shortSound = switchSound.label
                                    .removePrefix("MX ")
                                    .replace("Buckling Spring", "Spring")
                                    .replace("Holy Pandas", "Pandas")
                                    .replace("Blue Alps", "Alps")
                                MechStripChip(
                                    label = shortSound,
                                    onClick = { soundMenuOpen = true },
                                    tag = "mech_portrait_sound_chip",
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                )
                                DropdownMenu(expanded = soundMenuOpen, onDismissRequest = { soundMenuOpen = false }) {
                                    MechSwitchSound.entries.forEach { option ->
                                        DropdownMenuItem(
                                            text = { Text(option.label) },
                                            onClick = { switchSound = option; soundMenuOpen = false; audioPlayer.play(option) }
                                        )
                                    }
                                }
                            }
                            Box(modifier = Modifier.weight(1f)) {
                                MechStripChip(
                                    label = theme.label,
                                    onClick = { themeMenuOpen = true },
                                    tag = "mech_portrait_theme_chip",
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                )
                                DropdownMenu(expanded = themeMenuOpen, onDismissRequest = { themeMenuOpen = false }) {
                                    MechKeycapTheme.entries.forEach { option ->
                                        DropdownMenuItem(
                                            text = { Text(option.label) },
                                            onClick = { theme = option; themeMenuOpen = false }
                                        )
                                    }
                                }
                            }
                            Surface(
                                onClick = { onRequestLandscape?.invoke() },
                                enabled = onRequestLandscape != null,
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("mech_open_landscape_btn")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.OrientationSwitch,
                                        contentDescription = "Open full landscape keyboard",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                if (portraitPadMode == PortraitPadMode.T9) {
                    MechT9Keypad(
                        theme = theme,
                        capsOn = capsOn,
                        onToggleCaps = {
                            capsOn = !capsOn
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            audioPlayer.play(switchSound)
                        },
                        onKeyClickFeedback = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            audioPlayer.play(switchSound)
                        },
                        onCommitChar = { ch ->
                            if (onSendText != null) {
                                onSendText(ch.toString())
                            } else {
                                val (usage, mods, adb) = charToHidOrAdb(ch)
                                onSendKey(usage, mods, adb)
                            }
                        },
                        onSendKey = onSendKey,
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    )
                } else {
                    Column(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        numpadRows.forEach { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth().weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                row.forEach { key ->
                                    MechKeycap(
                                        key = key,
                                        theme = theme,
                                        latched = (key.modKind == "NUM" && numOn),
                                        showUpper = !numOn,
                                        onClick = { handleKey(key) },
                                        modifier = Modifier.weight(key.widthUnits).fillMaxHeight()
                                    )
                                }
                            }
                        }
                    }
                }
            }
            return@BoxWithConstraints
        }

        val rows = remember(layout) { buildMechRows(layout) }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .testTag("mechanical_keyboard_deck"),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Top bar: CAPS / NUM / SCR LEDs + Layout + Switch Sound + Keycap Theme selectors
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LockLed("CAPS", capsOn)
                    LockLed("NUM", numOn)
                    LockLed("SCR", scrOn)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box {
                        MechToolbarChip(layout.label, { layoutMenuOpen = true }, "mech_layout_chip")
                        DropdownMenu(expanded = layoutMenuOpen, onDismissRequest = { layoutMenuOpen = false }) {
                            MechLayout.entries.forEach { opt ->
                                DropdownMenuItem(
                                    text = { Text(opt.label) },
                                    onClick = { layout = opt; layoutMenuOpen = false }
                                )
                            }
                        }
                    }
                    Box {
                        MechToolbarChip(switchSound.label, { soundMenuOpen = true }, "mech_sound_chip")
                        DropdownMenu(expanded = soundMenuOpen, onDismissRequest = { soundMenuOpen = false }) {
                            MechSwitchSound.entries.forEach { opt ->
                                DropdownMenuItem(
                                    text = { Text(opt.label) },
                                    onClick = { switchSound = opt; soundMenuOpen = false; audioPlayer.play(opt) }
                                )
                            }
                        }
                    }
                    Box {
                        MechToolbarChip(theme.label, { themeMenuOpen = true }, "mech_theme_chip")
                        DropdownMenu(expanded = themeMenuOpen, onDismissRequest = { themeMenuOpen = false }) {
                            MechKeycapTheme.entries.forEach { opt ->
                                DropdownMenuItem(
                                    text = { Text(opt.label) },
                                    onClick = { theme = opt; themeMenuOpen = false }
                                )
                            }
                        }
                    }
                }
            }

            // Outer mechanical keyboard frame
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = theme.modSkirt,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    rows.forEach { rowKeys ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            rowKeys.forEach { key ->
                                val modLatched = when (key.modKind) {
                                    "CTRL" -> ctrlHeld
                                    "SHIFT" -> shiftHeld
                                    "ALT" -> altHeld
                                    "META" -> metaHeld
                                    "CAPS" -> capsOn
                                    else -> false
                                }
                                MechKeycap(
                                    key = key,
                                    theme = theme,
                                    latched = modLatched,
                                    showUpper = shiftHeld || (capsOn && key.label.length == 1 && key.label[0].isLetter()),
                                    onClick = { handleKey(key) },
                                    modifier = Modifier
                                        .weight(key.widthUnits)
                                        .fillMaxHeight()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LockLed(label: String, active: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(if (active) Color(0xFF4ADE80) else MaterialTheme.colorScheme.outlineVariant)
        )
        Text(
            text = label,
            style = MonoTextStyle.copy(fontSize = 10.sp),
            color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun MechToolbarChip(label: String, onClick: () -> Unit, tag: String) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.heightIn(min = 38.dp).testTag(tag)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MechStripChip(label: String, onClick: () -> Unit, tag: String, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.heightIn(min = 48.dp).testTag(tag)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
            Text(
                text = label,
                style = MonoTextStyle.copy(fontSize = 10.sp),
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private data class T9KeySpec(
    val digit: String,
    val letters: String,
    val cycleChars: String,
    val tag: String
)

private val T9_KEY_ROWS = listOf(
    listOf(
        T9KeySpec("1", ".,?!", ".,?!1@", "t9_key_1"),
        T9KeySpec("2", "ABC", "abc2", "t9_key_2"),
        T9KeySpec("3", "DEF", "def3", "t9_key_3")
    ),
    listOf(
        T9KeySpec("4", "GHI", "ghi4", "t9_key_4"),
        T9KeySpec("5", "JKL", "jkl5", "t9_key_5"),
        T9KeySpec("6", "MNO", "mno6", "t9_key_6")
    ),
    listOf(
        T9KeySpec("7", "PQRS", "pqrs7", "t9_key_7"),
        T9KeySpec("8", "TUV", "tuv8", "t9_key_8"),
        T9KeySpec("9", "WXYZ", "wxyz9", "t9_key_9")
    )
)

@Composable
private fun MechT9Keypad(
    theme: MechKeycapTheme,
    capsOn: Boolean,
    onToggleCaps: () -> Unit,
    onKeyClickFeedback: () -> Unit,
    onCommitChar: (Char) -> Unit,
    onSendKey: (hidUsage: Byte?, hidMods: Byte, adbKeyCode: Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    var pendingDigit by remember { mutableStateOf<String?>(null) }
    var cycleIdx by remember { mutableIntStateOf(0) }
    var commitNonce by remember { mutableIntStateOf(0) }

    val activeSpec = remember(pendingDigit) {
        T9_KEY_ROWS.flatten().firstOrNull { it.digit == pendingDigit }
    }
    val activeIdx = activeSpec?.let { cycleIdx % it.cycleChars.length } ?: 0
    val pendingChar: Char? = activeSpec?.let { spec ->
        val raw = spec.cycleChars[activeIdx]
        if (capsOn && raw.isLetter()) raw.uppercaseChar() else raw
    }

    fun flushPending() {
        val ch = pendingChar ?: return
        onCommitChar(ch)
        pendingDigit = null
        cycleIdx = 0
    }

    LaunchedEffect(commitNonce, pendingDigit) {
        if (pendingDigit != null) {
            delay(850L)
            flushPending()
        }
    }

    Column(
        modifier = modifier
            .padding(top = 2.dp)
            .testTag("mech_t9_keypad"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Sleek candidate preview bar showing active multi-tap cycle
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (activeSpec != null) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
            border = BorderStroke(
                1.dp,
                if (activeSpec != null) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                }
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (activeSpec != null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        activeSpec.cycleChars.forEachIndexed { idx, rawCh ->
                            val display = if (capsOn && rawCh.isLetter()) rawCh.uppercaseChar() else rawCh
                            val selected = idx == activeIdx
                            Surface(
                                shape = CircleShape,
                                color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                modifier = Modifier.size(if (selected) 26.dp else 22.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = display.toString(),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        text = "Tap repeatedly to cycle letters",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (capsOn) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    }
                ) {
                    Text(
                        text = if (capsOn) "ABC" else "abc",
                        style = MonoTextStyle.copy(fontSize = 11.sp),
                        fontWeight = FontWeight.SemiBold,
                        color = if (capsOn) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }

        // Main 3x3 phone-style dialpad grid
        T9_KEY_ROWS.forEach { row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                row.forEach { spec ->
                    val isCycling = pendingDigit == spec.digit
                    val lettersText = if (capsOn) spec.letters else spec.letters.lowercase()
                    T9DialKey(
                        primary = spec.digit,
                        secondary = lettersText,
                        active = isCycling,
                        accent = false,
                        onClick = {
                            onKeyClickFeedback()
                            if (pendingDigit == spec.digit) {
                                cycleIdx = (cycleIdx + 1) % spec.cycleChars.length
                            } else {
                                flushPending()
                                pendingDigit = spec.digit
                                cycleIdx = 0
                            }
                            commitNonce += 1
                        },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag(spec.tag)
                    )
                }
            }
        }

        // * Caps · 0 Space · # Enter
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.92f),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            T9DialKey(
                primary = "*",
                secondary = if (capsOn) "CAPS ON" else "Caps",
                active = capsOn,
                accent = false,
                onClick = {
                    flushPending()
                    onToggleCaps()
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("t9_key_star")
            )
            T9DialKey(
                primary = "0",
                secondary = if (pendingChar != null) "Next" else "Space",
                active = false,
                accent = false,
                onClick = {
                    onKeyClickFeedback()
                    if (pendingChar != null) {
                        flushPending()
                    } else {
                        onSendKey(HidKeyMap.KEY_SPACE, 0, 62)
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("t9_key_0")
            )
            T9DialKey(
                primary = "#",
                secondary = "Enter",
                active = false,
                accent = true,
                onClick = {
                    onKeyClickFeedback()
                    flushPending()
                    onSendKey(HidKeyMap.KEY_ENTER, 0, 66)
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("t9_key_hash")
            )
        }

        // Clean utility row: Backspace · literal 0 · Commit pending char
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            T9ActionPill(
                label = if (pendingDigit != null) "Clear" else "Bksp",
                highlighted = false,
                onClick = {
                    onKeyClickFeedback()
                    if (pendingDigit != null) {
                        pendingDigit = null
                        cycleIdx = 0
                    } else {
                        onSendKey(HidKeyMap.KEY_BACKSPACE, 0, 67)
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("t9_bksp")
            )
            T9ActionPill(
                label = "0",
                highlighted = false,
                onClick = {
                    onKeyClickFeedback()
                    flushPending()
                    onCommitChar('0')
                },
                modifier = Modifier
                    .weight(0.7f)
                    .fillMaxHeight()
                    .testTag("t9_digit_0")
            )
            T9ActionPill(
                label = if (pendingChar != null) "Send '$pendingChar'" else "Send",
                highlighted = pendingChar != null,
                onClick = {
                    onKeyClickFeedback()
                    flushPending()
                },
                modifier = Modifier
                    .weight(1.1f)
                    .fillMaxHeight()
                    .testTag("t9_send")
            )
        }
    }
}

@Composable
private fun T9DialKey(
    primary: String,
    secondary: String,
    active: Boolean,
    accent: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor = when {
        active -> MaterialTheme.colorScheme.primaryContainer
        accent -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val borderColor = when {
        active -> MaterialTheme.colorScheme.primary
        accent -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
    }
    val primaryColor = when {
        active -> MaterialTheme.colorScheme.onPrimaryContainer
        accent -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    val secondaryColor = when {
        active -> MaterialTheme.colorScheme.primary
        accent -> MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        border = BorderStroke(if (active) 1.5.dp else 1.dp, borderColor),
        tonalElevation = if (active) 3.dp else 1.dp,
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = primary,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = 23.sp,
                    lineHeight = 25.sp
                ),
                fontWeight = FontWeight.SemiBold,
                color = primaryColor,
                maxLines = 1
            )
            Text(
                text = secondary,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    letterSpacing = 0.9.sp
                ),
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                color = secondaryColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun T9ActionPill(
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (highlighted) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        border = BorderStroke(
            1.dp,
            if (highlighted) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
            }
        ),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (highlighted) FontWeight.Bold else FontWeight.SemiBold,
                color = if (highlighted) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun charToHidOrAdb(ch: Char): Triple<Byte?, Byte, Int?> {
    val shift = BluetoothHidController.MOD_SHIFT
    val lower = ch.lowercaseChar()
    if (lower in 'a'..'z') {
        val offset = lower - 'a'
        return Triple((0x04 + offset).toByte(), if (ch.isUpperCase()) shift else 0, 29 + offset)
    }
    if (ch in '1'..'9') {
        val offset = ch - '1'
        return Triple((0x1E + offset).toByte(), 0, 8 + offset)
    }
    return when (ch) {
        '0' -> Triple(0x27.toByte(), 0, 7)
        '.' -> Triple(0x37.toByte(), 0, 56)
        ',' -> Triple(0x36.toByte(), 0, 55)
        '?' -> Triple(0x38.toByte(), shift, 76)
        '!' -> Triple(0x1E.toByte(), shift, 8)
        '@' -> Triple(0x1F.toByte(), shift, 9)
        else -> Triple(HidKeyMap.KEY_SPACE, 0, 62)
    }
}

@Composable
private fun MechKeycap(
    key: MechKey,
    theme: MechKeycapTheme,
    latched: Boolean,
    showUpper: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val travelY by animateDpAsState(targetValue = if (pressed || latched) 2.dp else 0.dp, label = "keyTravel")

    val skirt = when (key.role) {
        MechKeyRole.ACCENT -> theme.accentSkirt
        MechKeyRole.MOD -> theme.modSkirt
        MechKeyRole.ALPHA -> theme.alphaSkirt
    }
    val face = when {
        latched -> theme.accentFace
        key.role == MechKeyRole.ACCENT -> theme.accentFace
        key.role == MechKeyRole.MOD -> theme.modFace
        else -> theme.alphaFace
    }
    val ink = when {
        latched -> theme.accentInk
        key.role == MechKeyRole.ACCENT -> theme.accentInk
        key.role == MechKeyRole.MOD -> theme.modInk
        else -> theme.alphaInk
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(skirt)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(start = 1.dp, end = 1.dp, top = 1.dp, bottom = 3.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset(y = travelY)
                .clip(RoundedCornerShape(4.dp))
                .background(face),
            contentAlignment = Alignment.Center
        ) {
            if (key.shiftLabel != null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text(
                        text = key.shiftLabel,
                        fontSize = 7.sp,
                        lineHeight = 8.sp,
                        color = ink.copy(alpha = if (showUpper) 1f else 0.55f),
                        maxLines = 1
                    )
                    Text(
                        text = key.label,
                        fontSize = 10.sp,
                        lineHeight = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = ink.copy(alpha = if (showUpper) 0.55f else 1f),
                        maxLines = 1
                    )
                }
            } else {
                val display = if (key.label.length == 1 && key.label[0].isLetter() && showUpper) key.label.uppercase() else key.label
                Text(
                    text = display,
                    fontSize = if (key.label.length > 4) 8.sp else 10.sp,
                    fontWeight = if (key.role == MechKeyRole.ACCENT) FontWeight.Bold else FontWeight.Medium,
                    color = ink,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip
                )
            }
        }
    }
}

private fun alphaKey(ch: Char, usage: Byte, adb: Int) = MechKey(ch.toString(), null, 1f, usage, adb, MechKeyRole.ALPHA)

private fun buildMechRows(layout: MechLayout): List<List<MechKey>> {
    val includeFnRow = layout != MechLayout.STANDARD_65 && layout != MechLayout.HHKB_60
    val includeNavCol = layout != MechLayout.HHKB_60

    val fnRow = listOf(
        MechKey("Esc", null, 1.1f, HidKeyMap.KEY_ESC, 111, MechKeyRole.ACCENT),
        MechKey("F1", null, 1f, 0x3A, 131, MechKeyRole.MOD),
        MechKey("F2", null, 1f, 0x3B, 132, MechKeyRole.MOD),
        MechKey("F3", null, 1f, 0x3C, 133, MechKeyRole.MOD),
        MechKey("F4", null, 1f, 0x3D, 134, MechKeyRole.MOD),
        MechKey("F5", null, 1f, 0x3E, 135, MechKeyRole.MOD),
        MechKey("F6", null, 1f, 0x3F, 136, MechKeyRole.MOD),
        MechKey("F7", null, 1f, 0x40, 137, MechKeyRole.MOD),
        MechKey("F8", null, 1f, 0x41, 138, MechKeyRole.MOD),
        MechKey("F9", null, 1f, 0x42, 139, MechKeyRole.MOD),
        MechKey("F10", null, 1f, 0x43, 140, MechKeyRole.MOD),
        MechKey("F11", null, 1f, 0x44, 141, MechKeyRole.MOD),
        MechKey("F12", null, 1f, 0x45, 142, MechKeyRole.MOD),
        MechKey("Del", null, 1.1f, HidKeyMap.KEY_DELETE, 112, MechKeyRole.MOD)
    )

    val numRow = buildList {
        if (!includeFnRow) add(MechKey("Esc", null, 1f, HidKeyMap.KEY_ESC, 111, MechKeyRole.ACCENT))
        else add(MechKey("`", "~", 1f, 0x35, 68, MechKeyRole.MOD))
        add(MechKey("1", "!", 1f, 0x1E, 8))
        add(MechKey("2", "@", 1f, 0x1F, 9))
        add(MechKey("3", "#", 1f, 0x20, 10))
        add(MechKey("4", "$", 1f, 0x21, 11))
        add(MechKey("5", "%", 1f, 0x22, 12))
        add(MechKey("6", "^", 1f, 0x23, 13))
        add(MechKey("7", "&", 1f, 0x24, 14))
        add(MechKey("8", "*", 1f, 0x25, 15))
        add(MechKey("9", "(", 1f, 0x26, 16))
        add(MechKey("0", ")", 1f, 0x27, 7))
        add(MechKey("-", "_", 1f, 0x2D, 69))
        add(MechKey("=", "+", 1f, 0x2E, 70))
        add(MechKey("Bksp", null, if (layout == MechLayout.HHKB_60) 1.5f else 1.85f, HidKeyMap.KEY_BACKSPACE, 67, MechKeyRole.MOD))
        if (includeNavCol) add(MechKey("Home", null, 1.05f, 0x4A.toByte(), 122, MechKeyRole.MOD))
    }

    val qwertyRow = buildList {
        add(MechKey("Tab", null, 1.45f, HidKeyMap.KEY_TAB, 61, MechKeyRole.MOD))
        add(alphaKey('q', 0x14, 45))
        add(alphaKey('w', 0x1A, 51))
        add(alphaKey('e', 0x08, 33))
        add(alphaKey('r', 0x15, 46))
        add(alphaKey('t', 0x17, 48))
        add(alphaKey('y', 0x1C, 53))
        add(alphaKey('u', 0x18, 49))
        add(alphaKey('i', 0x0C, 37))
        add(alphaKey('o', 0x12, 43))
        add(alphaKey('p', 0x13, 44))
        add(MechKey("[", "{", 1f, 0x2F, 71))
        add(MechKey("]", "}", 1f, 0x30, 72))
        add(MechKey("\\", "|", 1.4f, 0x31, 73))
        if (includeNavCol) add(MechKey("PgUp", null, 1.05f, HidKeyMap.KEY_PAGE_UP, 92, MechKeyRole.MOD))
    }

    val homeRow = buildList {
        add(MechKey(if (layout == MechLayout.HHKB_60) "Ctrl" else "Caps", null, 1.75f, if (layout == MechLayout.HHKB_60) null else 0x39.toByte(), if (layout == MechLayout.HHKB_60) 113 else 115, MechKeyRole.MOD, if (layout == MechLayout.HHKB_60) "CTRL" else "CAPS"))
        add(alphaKey('a', 0x04, 29))
        add(alphaKey('s', 0x16, 47))
        add(alphaKey('d', 0x07, 32))
        add(alphaKey('f', 0x09, 34))
        add(alphaKey('g', 0x0A, 35))
        add(alphaKey('h', 0x0B, 36))
        add(alphaKey('j', 0x0D, 38))
        add(alphaKey('k', 0x0E, 39))
        add(alphaKey('l', 0x0F, 40))
        add(MechKey(";", ":", 1f, 0x33, 74))
        add(MechKey("'", "\"", 1f, 0x34, 75))
        add(MechKey("Enter", null, 2.15f, HidKeyMap.KEY_ENTER, 66, MechKeyRole.ACCENT))
        if (includeNavCol) add(MechKey("PgDn", null, 1.05f, HidKeyMap.KEY_PAGE_DOWN, 93, MechKeyRole.MOD))
    }

    val zRow = buildList {
        add(MechKey("Shift", null, 2.15f, null, 59, MechKeyRole.MOD, "SHIFT"))
        add(alphaKey('z', 0x1D, 54))
        add(alphaKey('x', 0x1B, 52))
        add(alphaKey('c', 0x06, 31))
        add(alphaKey('v', 0x19, 50))
        add(alphaKey('b', 0x05, 30))
        add(alphaKey('n', 0x11, 42))
        add(alphaKey('m', 0x10, 41))
        add(MechKey(",", "<", 1f, 0x36, 55))
        add(MechKey(".", ">", 1f, 0x37, 56))
        add(MechKey("/", "?", 1f, 0x38, 76))
        add(MechKey("Shift", null, 1.65f, null, 60, MechKeyRole.MOD, "SHIFT"))
        if (layout != MechLayout.HHKB_60) {
            add(MechKey("↑", null, 1f, HidKeyMap.KEY_UP, 19, MechKeyRole.ACCENT))
            add(MechKey("End", null, 1.05f, 0x4D.toByte(), 123, MechKeyRole.MOD))
        } else {
            add(MechKey("Fn", null, 1.05f, null, null, MechKeyRole.MOD, "FN"))
        }
    }

    val bottomRow = buildList {
        add(MechKey("Ctrl", null, 1.25f, null, 113, MechKeyRole.MOD, "CTRL"))
        add(MechKey("Win", null, 1.2f, null, 117, MechKeyRole.MOD, "META"))
        add(MechKey("Alt", null, 1.2f, null, 57, MechKeyRole.MOD, "ALT"))
        add(MechKey("", null, if (layout == MechLayout.HHKB_60) 6.6f else 5.8f, HidKeyMap.KEY_SPACE, 62, MechKeyRole.ALPHA))
        add(MechKey("Alt", null, 1.15f, null, 58, MechKeyRole.MOD, "ALT"))
        add(MechKey("Fn", null, 1.1f, null, null, MechKeyRole.MOD, "FN"))
        if (layout != MechLayout.HHKB_60) {
            add(MechKey("Ctrl", null, 1.1f, null, 114, MechKeyRole.MOD, "CTRL"))
            add(MechKey("←", null, 1f, HidKeyMap.KEY_LEFT, 21, MechKeyRole.ACCENT))
            add(MechKey("↓", null, 1f, HidKeyMap.KEY_DOWN, 20, MechKeyRole.ACCENT))
            add(MechKey("→", null, 1f, HidKeyMap.KEY_RIGHT, 22, MechKeyRole.ACCENT))
        } else {
            add(MechKey("Win", null, 1.2f, null, 118, MechKeyRole.MOD, "META"))
        }
    }

    return buildList {
        if (includeFnRow) add(fnRow)
        add(numRow)
        add(qwertyRow)
        add(homeRow)
        add(zRow)
        add(bottomRow)
    }
}
