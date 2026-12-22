package com.example

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import com.example.core.rdp.FreeRdpSessionClient
import com.freerdp.freerdpcore.services.LibFreeRDP

@Composable
internal fun NativeDesktop(client: FreeRdpSessionClient) {
    val state by client.state.collectAsState()
    val request by client.login.collectAsState()
    if (!state.isConnecting && !state.isConnected) return
    Dialog(
        onDismissRequest = { client.disconnect() },
        properties = DialogProperties(
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            securePolicy = SecureFlagPolicy.SecureOn
        )
    ) {
        MaterialTheme(colorScheme = darkColorScheme()) {
            Surface(Modifier.fillMaxSize()) {
                val login = request
                if (login != null) {
                    key(login) { Credentials(client, login, state.endpoint) }
                } else {
                    Column(Modifier.fillMaxSize().imePadding()) {
                        Row(Modifier.horizontalScroll(rememberScrollState())) {
                            Button(onClick = { client.disconnect() }) { Text("Disconnect") }
                            if (state.isConnected) {
                                for ((name, vk) in listOf("Enter" to 13, "Tab" to 9, "Esc" to 27, "Backspace" to 8)) {
                                    TextButton(onClick = { LibFreeRDP.key(vk) }) { Text(name) }
                                }
                            } else Text(state.statusDetail, Modifier.padding(14.dp))
                        }
                        if (state.isConnected) {
                            AndroidView(factory = { DesktopView(it) },
                                modifier = Modifier.weight(1f).fillMaxWidth().background(Color.Black))
                            var text by remember { mutableStateOf("") }
                            var failed by remember { mutableStateOf(false) }
                            Row(Modifier.fillMaxWidth()) {
                                OutlinedTextField(text, { text = it.take(256) }, Modifier.weight(1f),
                                    singleLine = true, label = { Text(if (failed) "Text input failed" else "Send text") })
                                Button(onClick = {
                                    failed = !LibFreeRDP.type(text)
                                    if (!failed) text = ""
                                }) { Text("Send") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Credentials(client: FreeRdpSessionClient, login: FreeRdpSessionClient.Login, endpoint: String) {
    var user by remember { mutableStateOf(login.config.username) }
    var domain by remember { mutableStateOf(login.config.domain) }
    var password by remember { mutableStateOf("") }
    var verified by remember { mutableStateOf(false) }
    Column(Modifier.imePadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Sign in to $endpoint", style = MaterialTheme.typography.headlineSmall)
        Text("1280 × 720 • Auto uses NLA • Host audio or mute • No device or clipboard sharing")
        login.fingerprint?.let {
            Text("Untrusted certificate. Compare this fingerprint with the server administrator before continuing.")
            Text(it)
            Row {
                Checkbox(verified, { value -> verified = value })
                Text("I verified this fingerprint. Trust it for this session only.")
            }
        }
        OutlinedTextField(user, { user = it }, label = { Text("Username") }, singleLine = true)
        OutlinedTextField(domain, { domain = it }, label = { Text("Domain (optional)") }, singleLine = true)
        OutlinedTextField(password, { password = it }, label = { Text("Password") },
            visualTransformation = PasswordVisualTransformation(), singleLine = true)
        Row {
            Button(enabled = user.isNotBlank() && password.isNotEmpty() &&
                (login.fingerprint == null || verified), onClick = {
                client.signIn(login, user, domain, password)
                password = ""
            }) { Text("Connect") }
            TextButton(onClick = { client.disconnect() }) { Text("Cancel") }
        }
    }
}

private class DesktopView(context: Context) : View(context) {
    private val dest = RectF()
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private var dragging = false
    private var w = 0
    private var h = 0

    init { setLayerType(LAYER_TYPE_SOFTWARE, null) }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        LibFreeRDP.observe { postInvalidateOnAnimation() }
    }

    override fun onDetachedFromWindow() {
        LibFreeRDP.observe(null)
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        synchronized(LibFreeRDP::class.java) {
            val bitmap = LibFreeRDP.frame() ?: return
            w = bitmap.width
            h = bitmap.height
            val scale = minOf(width.toFloat() / w, height.toFloat() / h)
            val left = (width - scale * w) / 2
            val top = (height - scale * h) / 2
            dest.set(left, top, width - left, height - top)
            canvas.drawBitmap(bitmap, null, dest, paint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (dest.isEmpty) return false
        val x = ((event.x - dest.left) * w / dest.width()).toInt().coerceIn(0, w - 1)
        val y = ((event.y - dest.top) * h / dest.height()).toInt().coerceIn(0, h - 1)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (!dest.contains(event.x, event.y)) return false
                LibFreeRDP.pointer(x, y, 0x0800)
                dragging = LibFreeRDP.pointer(x, y, 0x9000)
            }
            MotionEvent.ACTION_MOVE -> if (dragging) LibFreeRDP.pointer(x, y, 0x0800)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (dragging) LibFreeRDP.pointer(x, y, 0x1000)
                dragging = false
            }
        }
        return true
    }
}
