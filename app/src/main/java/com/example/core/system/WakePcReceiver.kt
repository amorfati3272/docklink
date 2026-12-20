package com.example.core.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.example.core.integrations.WakeOnLanClient
import com.example.data.DockPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Sends a Wake-on-LAN magic packet from the DockLink Home Screen widget without launching the UI.
 */
class WakePcReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION_WAKE_PC) return
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        val mainHandler = Handler(Looper.getMainLooper())
        val receiverScope = CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO)
        receiverScope.launch {
            try {
                val prefs = (appContext as? com.example.DockLinkApplication)?.preferences
                    ?: DockPreferences(appContext)
                val settings = prefs.settingsFlow.first()
                val mac = settings.homePcMacAddress.trim()
                if (mac.isBlank()) {
                    mainHandler.post {
                        Toast.makeText(
                            appContext,
                            "Set Home PC MAC in Hub settings first",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    return@launch
                }
                val result = WakeOnLanClient.sendMagicPacket(
                    macAddress = mac,
                    broadcastIp = settings.homePcBroadcastIp,
                    port = settings.homePcWolPort
                )
                val message = result.fold(
                    onSuccess = { "Magic packet sent to $mac" },
                    onFailure = { "Wake PC failed: ${it.message ?: "unknown error"}" }
                )
                mainHandler.post {
                    Toast.makeText(appContext, message, Toast.LENGTH_SHORT).show()
                }
            } finally {
                pendingResult.finish()
                receiverScope.coroutineContext[kotlinx.coroutines.Job]?.cancel()
            }
        }
    }

    companion object {
        const val ACTION_WAKE_PC = "com.example.action.WIDGET_WAKE_PC"
    }
}
