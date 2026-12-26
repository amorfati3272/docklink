package com.example.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.view.KeyEvent
import com.example.core.adb.ShizukuBridge
import com.example.core.model.RemoteMode
import com.example.core.moonlight.MoonlightSessionClient
import com.example.core.rdp.FreeRdpSessionClient
import com.example.core.remotedesktop.DeskflowInputEvent
import com.example.core.remotedesktop.ExtraRemoteClient
import com.example.core.vnc.VncSessionClient
import com.example.data.DockSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Coordinates remote desktop input dispatch (Moonlight, RDP, VNC, Deskflow) and
 * incoming Deskflow KVM pointer/key/clipboard events.
 */
internal class DeskflowAndRemoteInputDelegate(
    private val app: Application,
    private val scope: CoroutineScope,
    private val settingsProvider: () -> DockSettings,
    private val moonlightSessionClient: MoonlightSessionClient,
    private val freeRdpSessionClient: FreeRdpSessionClient,
    private val vncSessionClient: VncSessionClient,
    private val extraRemoteClient: ExtraRemoteClient,
    private val shizukuBridge: ShizukuBridge,
    private val logEvent: (category: String, message: String) -> Unit,
    private val showBanner: (String) -> Unit
) {
    @Volatile private var deskflowCursorX: Int = 540
    @Volatile private var deskflowCursorY: Int = 960
    @Volatile private var deskflowPrimaryDown: Boolean = false
    @Volatile private var lastDeskflowClipboardText: String = ""

    fun initializeDeskflowListener() {
        val dm = app.resources.displayMetrics
        extraRemoteClient.deskflowScreenWidth = dm.widthPixels.coerceAtLeast(320)
        extraRemoteClient.deskflowScreenHeight = dm.heightPixels.coerceAtLeast(320)
        deskflowCursorX = extraRemoteClient.deskflowScreenWidth / 2
        deskflowCursorY = extraRemoteClient.deskflowScreenHeight / 2
        extraRemoteClient.onDeskflowInput = { event ->
            handleIncomingDeskflowEvent(event)
        }
    }

    fun dispatchGameStreamInput(summary: String) {
        val s = settingsProvider()
        val cfg = s.moonlightVPlusConfig
        val includeGyro = cfg.gyroAimEnabled || s.gamepadDsuServerEnabled
        moonlightSessionClient.dispatchGameStreamInput(
            summary = summary,
            spoofType = cfg.controllerSpoof,
            includeGyro = includeGyro
        )
    }

    fun dispatchRemoteDesktopInput(mode: RemoteMode, summary: String) {
        when (mode) {
            RemoteMode.MOONLIGHT -> dispatchGameStreamInput(summary)
            RemoteMode.RDP -> {
                freeRdpSessionClient.sendInputEvent(summary) { logEvent("RD_CONTROL", it) }
            }
            RemoteMode.VNC -> {
                val handled = when {
                    summary.startsWith("Text: ") -> vncSessionClient.sendText(summary.removePrefix("Text: "))
                    summary == "Mouse left click" -> vncSessionClient.setMouseButton(0x01, true) && vncSessionClient.setMouseButton(0x01, false)
                    summary == "Mouse right click" -> vncSessionClient.setMouseButton(0x02, true) && vncSessionClient.setMouseButton(0x02, false)
                    summary == "Mouse middle click" -> vncSessionClient.setMouseButton(0x04, true) && vncSessionClient.setMouseButton(0x04, false)
                    summary == "Mouse left down" -> vncSessionClient.setMouseButton(0x01, true)
                    summary == "Mouse left up" -> vncSessionClient.setMouseButton(0x01, false)
                    summary == "Mouse right down" -> vncSessionClient.setMouseButton(0x02, true)
                    summary == "Mouse right up" -> vncSessionClient.setMouseButton(0x02, false)
                    summary == "Mouse middle down" -> vncSessionClient.setMouseButton(0x04, true)
                    summary == "Mouse middle up" -> vncSessionClient.setMouseButton(0x04, false)
                    summary.startsWith("Mouse (") -> {
                        val m = Regex("""Mouse \((-?\d+),(-?\d+)\)(?:\s+wheel=(-?\d+))?""").find(summary)
                        if (m != null) {
                            val dx = m.groupValues[1].toIntOrNull() ?: 0
                            val dy = m.groupValues[2].toIntOrNull() ?: 0
                            val wheel = m.groupValues[3].toIntOrNull() ?: 0
                            vncSessionClient.sendRelativePointerDelta(dx, dy, wheel)
                        } else false
                    }
                    summary.startsWith("Mouse wheel ") -> {
                        val w = summary.removePrefix("Mouse wheel ").trim().toIntOrNull() ?: 0
                        vncSessionClient.sendRelativePointerDelta(0, 0, w)
                    }
                    summary.startsWith("Mouse zoom wheel=") -> {
                        val w = summary.removePrefix("Mouse zoom wheel=").trim().toIntOrNull() ?: 0
                        vncSessionClient.sendRelativePointerDelta(0, 0, w)
                    }
                    summary.startsWith("Key usage=") -> {
                        val m = Regex("""Key usage=(\d+)\s+mod=(\d+)""").find(summary)
                        if (m != null) {
                            val usage = m.groupValues[1].toIntOrNull() ?: 0
                            val mods = m.groupValues[2].toIntOrNull() ?: 0
                            vncSessionClient.sendHidKey(usage, mods)
                        } else false
                    }
                    summary.startsWith("Key adb=") -> {
                        val code = summary.removePrefix("Key adb=").trim().toIntOrNull()
                        if (code != null) vncSessionClient.sendAdbKey(code) else false
                    }
                    summary.startsWith("Media ") -> {
                        vncSessionClient.sendMediaAction(summary.removePrefix("Media ").trim())
                    }
                    summary.startsWith("Macro ") -> {
                        val payload = extractMacroPayload(summary)
                        val mappedMedia = mapMacroPayloadToMediaName(payload)
                        if (mappedMedia != null) vncSessionClient.sendMediaAction(mappedMedia) else {
                            logEvent("RD_CONTROL", "VNC macro unsupported: $summary")
                            false
                        }
                    }
                    summary.startsWith("Special ") -> {
                        val action = summary.removePrefix("Special ").trim()
                        if (vncSessionClient.isInputReady()) {
                            vncSessionClient.sendSpecialAction(action) { logEvent("RD_CONTROL", it) }
                            true
                        } else false
                    }
                    else -> false
                }
                if (!handled && !vncSessionClient.isInputReady()) {
                    logEvent("RD_CONTROL", "VNC RFB input inactive (connect with None or VNC Auth password) → $summary")
                }
            }
            RemoteMode.DESKFLOW -> {
                if (!extraRemoteClient.state.value.isKvmConnected) {
                    logEvent("RD_CONTROL", "Deskflow KVM not connected — skipped $summary")
                    return
                }
                val handled = when {
                    summary.startsWith("Text: ") -> {
                        val txt = summary.removePrefix("Text: ")
                        var sentAny = extraRemoteClient.sendDeskflowClipboard(txt)
                        for (ch in txt) {
                            val keyId = when (ch) {
                                '\n' -> 0xEF0D
                                '\t' -> 0xEF09
                                '\b' -> 0xEF08
                                else -> if (ch.code in 0x20..0x7E) ch.code else continue
                            }
                            extraRemoteClient.sendDeskflowKey(keyId = keyId, pressed = true)
                            extraRemoteClient.sendDeskflowKey(keyId = keyId, pressed = false)
                            sentAny = true
                        }
                        sentAny
                    }
                    summary == "Mouse left click" ->
                        extraRemoteClient.sendDeskflowMouseButton(1, true) && extraRemoteClient.sendDeskflowMouseButton(1, false)
                    summary == "Mouse right click" ->
                        extraRemoteClient.sendDeskflowMouseButton(3, true) && extraRemoteClient.sendDeskflowMouseButton(3, false)
                    summary == "Mouse middle click" ->
                        extraRemoteClient.sendDeskflowMouseButton(2, true) && extraRemoteClient.sendDeskflowMouseButton(2, false)
                    summary == "Mouse left down" -> extraRemoteClient.sendDeskflowMouseButton(1, true)
                    summary == "Mouse left up" -> extraRemoteClient.sendDeskflowMouseButton(1, false)
                    summary == "Mouse right down" -> extraRemoteClient.sendDeskflowMouseButton(3, true)
                    summary == "Mouse right up" -> extraRemoteClient.sendDeskflowMouseButton(3, false)
                    summary == "Mouse middle down" -> extraRemoteClient.sendDeskflowMouseButton(2, true)
                    summary == "Mouse middle up" -> extraRemoteClient.sendDeskflowMouseButton(2, false)
                    summary.startsWith("Mouse (") -> {
                        val m = Regex("""Mouse \((-?\d+),(-?\d+)\)(?:\s+wheel=(-?\d+))?""").find(summary)
                        if (m != null) {
                            val dx = m.groupValues[1].toIntOrNull() ?: 0
                            val dy = m.groupValues[2].toIntOrNull() ?: 0
                            val wheel = m.groupValues[3].toIntOrNull() ?: 0
                            var ok = if (dx != 0 || dy != 0) extraRemoteClient.sendDeskflowMouseRelMove(dx, dy) else true
                            if (wheel != 0) ok = extraRemoteClient.sendDeskflowMouseWheel(0, wheel * 120) && ok
                            ok
                        } else false
                    }
                    summary.startsWith("Mouse wheel ") -> {
                        val w = summary.removePrefix("Mouse wheel ").trim().toIntOrNull() ?: 0
                        extraRemoteClient.sendDeskflowMouseWheel(0, w * 120)
                    }
                    summary.startsWith("Mouse zoom wheel=") -> {
                        val w = summary.removePrefix("Mouse zoom wheel=").trim().toIntOrNull() ?: 0
                        extraRemoteClient.sendDeskflowKey(0xEFE3, pressed = true) &&
                            extraRemoteClient.sendDeskflowMouseWheel(0, w * 120) &&
                            extraRemoteClient.sendDeskflowKey(0xEFE3, pressed = false)
                    }
                    summary.startsWith("Key usage=") -> {
                        val m = Regex("""Key usage=(\d+)\s+mod=(\d+)""").find(summary)
                        if (m != null) {
                            val usage = m.groupValues[1].toIntOrNull() ?: 0
                            val mods = m.groupValues[2].toIntOrNull() ?: 0
                            sendDeskflowHidKey(usage, mods)
                        } else false
                    }
                    summary.startsWith("Key adb=") -> {
                        val code = summary.removePrefix("Key adb=").trim().toIntOrNull() ?: 0
                        val deskflowKey = androidKeyToDeskflowKeyId(code)
                        if (deskflowKey != null) {
                            extraRemoteClient.sendDeskflowKey(deskflowKey, pressed = true)
                            extraRemoteClient.sendDeskflowKey(deskflowKey, pressed = false)
                        } else false
                    }
                    summary.startsWith("Media ") -> {
                        sendDeskflowMediaAction(summary.removePrefix("Media ").trim())
                    }
                    summary.startsWith("Macro ") -> {
                        val mappedMedia = mapMacroPayloadToMediaName(extractMacroPayload(summary))
                        if (mappedMedia != null) sendDeskflowMediaAction(mappedMedia) else false
                    }
                    summary.startsWith("Special ") -> {
                        sendDeskflowSpecialAction(summary.removePrefix("Special ").trim())
                    }
                    else -> false
                }
                if (!handled) {
                    logEvent("RD_CONTROL", "Deskflow KVM unhandled command → $summary")
                }
            }
            RemoteMode.CHROME_REMOTE, RemoteMode.STEAM_REMOTE -> {
                logEvent("RD_CONTROL", "${mode.title} has no public third-party input socket — skipped.")
            }
            else -> {
                logEvent("RD_CONTROL", "${mode.title} → $summary")
            }
        }
    }

    private fun extractMacroPayload(summary: String): String =
        Regex("""\(([^)]+)\)$""").find(summary)?.groupValues?.get(1)?.trim().orEmpty()

    private fun mapMacroPayloadToMediaName(payload: String): String? = when (payload.uppercase()) {
        "PLAY_PAUSE", "MEDIA_PLAY_PAUSE" -> "PlayPause"
        "NEXT_TRACK", "MEDIA_NEXT" -> "NextTrack"
        "PREV_TRACK", "MEDIA_PREV" -> "PrevTrack"
        "VOL_UP", "VOLUME_UP" -> "VolUp"
        "VOL_DOWN", "VOLUME_DOWN" -> "VolDown"
        "MUTE" -> "Mute"
        "STOP" -> "Stop"
        "BACK" -> "Back"
        "HOME" -> "Home"
        "POWER" -> "Power"
        "TV_INPUT", "INPUT" -> "Input"
        else -> null
    }

    private fun sendDeskflowHidKey(usage: Int, mods: Int): Boolean {
        val shifted = (mods and 0x02) != 0 || (mods and 0x20) != 0
        val keyId = hidUsageToDeskflowKeyId(usage, shifted) ?: return false
        val ctrl = (mods and 0x01) != 0 || (mods and 0x10) != 0
        val alt = (mods and 0x04) != 0 || (mods and 0x40) != 0
        val meta = (mods and 0x08) != 0 || (mods and 0x80) != 0
        var ok = true
        if (ctrl) ok = extraRemoteClient.sendDeskflowKey(0xEFE3, pressed = true) && ok
        if (alt) ok = extraRemoteClient.sendDeskflowKey(0xEFE9, pressed = true) && ok
        if (meta) ok = extraRemoteClient.sendDeskflowKey(0xEFEB, pressed = true) && ok
        if (shifted) ok = extraRemoteClient.sendDeskflowKey(0xEFE1, pressed = true) && ok
        ok = extraRemoteClient.sendDeskflowKey(keyId, pressed = true) && ok
        ok = extraRemoteClient.sendDeskflowKey(keyId, pressed = false) && ok
        if (shifted) ok = extraRemoteClient.sendDeskflowKey(0xEFE1, pressed = false) && ok
        if (meta) ok = extraRemoteClient.sendDeskflowKey(0xEFEB, pressed = false) && ok
        if (alt) ok = extraRemoteClient.sendDeskflowKey(0xEFE9, pressed = false) && ok
        if (ctrl) ok = extraRemoteClient.sendDeskflowKey(0xEFE3, pressed = false) && ok
        return ok
    }

    private fun hidUsageToDeskflowKeyId(usage: Int, shifted: Boolean): Int? = when (usage) {
        in 0x04..0x1D -> (if (shifted) 'A' else 'a').code + (usage - 0x04)
        in 0x1E..0x26 -> (if (shifted) "!@#$%^&*(" else "123456789")[usage - 0x1E].code
        0x27 -> if (shifted) ')'.code else '0'.code
        0x28 -> 0xEF0D // Return
        0x29 -> 0xEF1B // Escape
        0x2A -> 0xEF08 // Backspace
        0x2B -> 0xEF09 // Tab
        0x2C -> 0x0020 // Space
        0x2D -> if (shifted) '_'.code else '-'.code
        0x2E -> if (shifted) '+'.code else '='.code
        0x2F -> if (shifted) '{'.code else '['.code
        0x30 -> if (shifted) '}'.code else ']'.code
        0x31 -> if (shifted) '|'.code else '\\'.code
        0x33 -> if (shifted) ':'.code else ';'.code
        0x34 -> if (shifted) '"'.code else '\''.code
        0x35 -> if (shifted) '~'.code else '`'.code
        0x36 -> if (shifted) '<'.code else ','.code
        0x37 -> if (shifted) '>'.code else '.'.code
        0x38 -> if (shifted) '?'.code else '/'.code
        in 0x3A..0x45 -> 0xEFBE + (usage - 0x3A) // F1..F12
        0x49 -> 0xEF63 // Insert
        0x4A -> 0xEF50 // Home
        0x4B -> 0xEF55 // Page Up
        0x4C -> 0xEFFF // Delete
        0x4D -> 0xEF57 // End
        0x4E -> 0xEF56 // Page Down
        0x4F -> 0xEF53 // Right
        0x50 -> 0xEF51 // Left
        0x51 -> 0xEF54 // Down
        0x52 -> 0xEF52 // Up
        else -> null
    }

    private fun sendDeskflowMediaAction(name: String): Boolean {
        val keyId = when (name) {
            "PrevTrack" -> 0x1008FF16
            "PlayPause" -> 0x1008FF14
            "NextTrack" -> 0x1008FF17
            "VolDown" -> 0x1008FF11
            "VolUp" -> 0x1008FF13
            "Mute" -> 0x1008FF12
            "Stop" -> 0x1008FF15
            "Back" -> 0xEF1B
            "Home" -> 0xEFEB
            "Power" -> 0x1008FF2A
            "Input" -> 0x1008FF59
            else -> return false
        }
        return extraRemoteClient.sendDeskflowKey(keyId, pressed = true) &&
            extraRemoteClient.sendDeskflowKey(keyId, pressed = false)
    }

    private fun sendDeskflowSpecialAction(action: String): Boolean = when (action.lowercase()) {
        "ctrl+alt+del", "ctrl_alt_del" ->
            extraRemoteClient.sendDeskflowKey(0xEFE3, pressed = true) &&
                extraRemoteClient.sendDeskflowKey(0xEFE9, pressed = true) &&
                extraRemoteClient.sendDeskflowKey(0xEFFF, pressed = true) &&
                extraRemoteClient.sendDeskflowKey(0xEFFF, pressed = false) &&
                extraRemoteClient.sendDeskflowKey(0xEFE9, pressed = false) &&
                extraRemoteClient.sendDeskflowKey(0xEFE3, pressed = false)
        "alt+tab", "alt_tab" ->
            extraRemoteClient.sendDeskflowKey(0xEFE9, pressed = true) &&
                extraRemoteClient.sendDeskflowKey(0xEF09, pressed = true) &&
                extraRemoteClient.sendDeskflowKey(0xEF09, pressed = false) &&
                extraRemoteClient.sendDeskflowKey(0xEFE9, pressed = false)
        "esc" -> extraRemoteClient.sendDeskflowKey(0xEF1B, pressed = true) && extraRemoteClient.sendDeskflowKey(0xEF1B, pressed = false)
        "tab" -> extraRemoteClient.sendDeskflowKey(0xEF09, pressed = true) && extraRemoteClient.sendDeskflowKey(0xEF09, pressed = false)
        "win", "super" -> extraRemoteClient.sendDeskflowKey(0xEFEB, pressed = true) && extraRemoteClient.sendDeskflowKey(0xEFEB, pressed = false)
        "enter" -> extraRemoteClient.sendDeskflowKey(0xEF0D, pressed = true) && extraRemoteClient.sendDeskflowKey(0xEF0D, pressed = false)
        else -> false
    }

    private fun handleIncomingDeskflowEvent(event: DeskflowInputEvent) {
        val w = extraRemoteClient.deskflowScreenWidth.coerceAtLeast(1)
        val h = extraRemoteClient.deskflowScreenHeight.coerceAtLeast(1)
        when (event) {
            is DeskflowInputEvent.ScreenEnter -> {
                deskflowCursorX = event.x.coerceIn(0, w - 1)
                deskflowCursorY = event.y.coerceIn(0, h - 1)
                logEvent("DESKFLOW", "Cursor entered screen at (${deskflowCursorX}, ${deskflowCursorY})")
            }
            is DeskflowInputEvent.ScreenLeave -> {
                if (deskflowPrimaryDown) {
                    deskflowPrimaryDown = false
                    scope.launch(Dispatchers.IO) {
                        shizukuBridge.injectMotionEvent("UP", deskflowCursorX, deskflowCursorY)
                    }
                }
            }
            is DeskflowInputEvent.MouseMove -> {
                deskflowCursorX = event.x.coerceIn(0, w - 1)
                deskflowCursorY = event.y.coerceIn(0, h - 1)
                if (deskflowPrimaryDown) {
                    scope.launch(Dispatchers.IO) {
                        shizukuBridge.injectMotionEvent("MOVE", deskflowCursorX, deskflowCursorY)
                    }
                }
            }
            is DeskflowInputEvent.MouseRelMove -> {
                deskflowCursorX = (deskflowCursorX + event.dx).coerceIn(0, w - 1)
                deskflowCursorY = (deskflowCursorY + event.dy).coerceIn(0, h - 1)
                if (deskflowPrimaryDown) {
                    scope.launch(Dispatchers.IO) {
                        shizukuBridge.injectMotionEvent("MOVE", deskflowCursorX, deskflowCursorY)
                    }
                }
            }
            is DeskflowInputEvent.MouseButton -> {
                scope.launch(Dispatchers.IO) {
                    when (event.buttonId) {
                        1 -> {
                            deskflowPrimaryDown = event.pressed
                            shizukuBridge.injectMotionEvent(
                                if (event.pressed) "DOWN" else "UP",
                                deskflowCursorX,
                                deskflowCursorY
                            )
                        }
                        3 -> if (event.pressed) shizukuBridge.injectKeyEvent(KeyEvent.KEYCODE_BACK)
                        2 -> if (event.pressed) shizukuBridge.injectKeyEvent(KeyEvent.KEYCODE_HOME)
                    }
                }
            }
            is DeskflowInputEvent.MouseWheel -> {
                val dy = if (event.yDelta > 0) 240 else if (event.yDelta < 0) -240 else 0
                if (dy != 0) {
                    scope.launch(Dispatchers.IO) {
                        val targetY = (deskflowCursorY + dy).coerceIn(0, h - 1)
                        shizukuBridge.injectSwipe(deskflowCursorX, deskflowCursorY, deskflowCursorX, targetY, 90)
                    }
                }
            }
            is DeskflowInputEvent.KeyEvent -> {
                if (!event.pressed) return
                scope.launch(Dispatchers.IO) {
                    when (event.keyId) {
                        0xEF08 -> shizukuBridge.injectKeyEvent(KeyEvent.KEYCODE_DEL)
                        0xEF09 -> shizukuBridge.injectKeyEvent(KeyEvent.KEYCODE_TAB)
                        0xEF0D -> shizukuBridge.injectKeyEvent(KeyEvent.KEYCODE_ENTER)
                        0xEF1B -> shizukuBridge.injectKeyEvent(KeyEvent.KEYCODE_BACK)
                        0xEF51 -> shizukuBridge.injectKeyEvent(KeyEvent.KEYCODE_DPAD_LEFT)
                        0xEF52 -> shizukuBridge.injectKeyEvent(KeyEvent.KEYCODE_DPAD_UP)
                        0xEF53 -> shizukuBridge.injectKeyEvent(KeyEvent.KEYCODE_DPAD_RIGHT)
                        0xEF54 -> shizukuBridge.injectKeyEvent(KeyEvent.KEYCODE_DPAD_DOWN)
                        0xEFFF -> shizukuBridge.injectKeyEvent(KeyEvent.KEYCODE_FORWARD_DEL)
                        in 0x20..0x7E -> shizukuBridge.injectText(event.keyId.toChar().toString())
                    }
                }
            }
            is DeskflowInputEvent.ClipboardText -> {
                val incoming = event.text
                if (incoming.isNotEmpty() && incoming != lastDeskflowClipboardText) {
                    lastDeskflowClipboardText = incoming
                    val applied = runCatching {
                        val cm = app.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("Deskflow", incoming))
                        cm != null
                    }.getOrDefault(false)
                    if (applied) {
                        logEvent("DESKFLOW", "Applied remote clipboard (${incoming.length} chars)")
                        showBanner("Deskflow clipboard synced (${incoming.length} chars)")
                    } else {
                        logEvent("DESKFLOW", "Received clipboard (${incoming.length} chars), ClipboardManager unavailable")
                    }
                }
            }
        }
    }

    fun pushLocalClipboardToDeskflow() {
        val text = runCatching {
            val cm = app.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.primaryClip?.getItemAt(0)?.coerceToText(app)?.toString().orEmpty()
        }.getOrDefault("")
        if (text.isBlank()) {
            showBanner("Local clipboard is empty")
            return
        }
        lastDeskflowClipboardText = text
        extraRemoteClient.sendDeskflowClipboard(text)
        logEvent("DESKFLOW", "Sent local clipboard (${text.length} chars)")
        showBanner("Sent clipboard to Deskflow (${text.length} chars)")
    }

    private fun androidKeyToDeskflowKeyId(code: Int): Int? = when (code) {
        KeyEvent.KEYCODE_DEL -> 0xEF08
        KeyEvent.KEYCODE_TAB -> 0xEF09
        KeyEvent.KEYCODE_ENTER -> 0xEF0D
        KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_BACK -> 0xEF1B
        KeyEvent.KEYCODE_DPAD_LEFT -> 0xEF51
        KeyEvent.KEYCODE_DPAD_UP -> 0xEF52
        KeyEvent.KEYCODE_DPAD_RIGHT -> 0xEF53
        KeyEvent.KEYCODE_DPAD_DOWN -> 0xEF54
        KeyEvent.KEYCODE_SPACE -> 0x0020
        KeyEvent.KEYCODE_FORWARD_DEL -> 0xEFFF
        else -> null
    }
}
