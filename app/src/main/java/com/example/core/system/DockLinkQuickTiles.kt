package com.example.core.system

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.example.MainActivity
import com.example.R

/**
 * Lightweight process-level mirror of live DockLink status used by Quick Settings tiles
 * and the Home Screen AppWidget without retaining any Activity or Context references.
 */
object DockLinkRuntimeStatus {
    @Volatile var isWebHubRunning: Boolean = false
    @Volatile var webHubPort: Int = 8765
    @Volatile var isStreaming: Boolean = false
    @Volatile var isHidConnected: Boolean = false
    @Volatile var activeModeLabel: String = "Dock"
}

/**
 * Quick Settings tile that jumps straight into DockLink's Touchpad surface.
 */
class TouchpadTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            state = if (DockLinkRuntimeStatus.isHidConnected) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            label = getString(R.string.tile_touchpad_label)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                subtitle = if (DockLinkRuntimeStatus.isHidConnected) "HID Ready" else "Open"
            }
            icon = Icon.createWithResource(this@TouchpadTileService, R.drawable.ic_shortcut_touchpad)
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        launchDockLinkSurface(this, "touchpad")
    }
}

/**
 * Quick Settings tile showing live Web Hub status/port and opening the Web Hub tab on tap.
 */
class WebHubTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        val running = DockLinkRuntimeStatus.isWebHubRunning
        val port = DockLinkRuntimeStatus.webHubPort
        qsTile?.apply {
            state = if (running) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            label = getString(R.string.tile_webhub_label)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                subtitle = if (running) "Live :$port" else "Offline"
            }
            icon = Icon.createWithResource(this@WebHubTileService, R.drawable.ic_shortcut_dock)
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        launchDockLinkSurface(this, "web_hub")
    }
}

private fun TileService.launchDockLinkSurface(context: Context, surface: String) {
    val intent = Intent(context, MainActivity::class.java).apply {
        action = Intent.ACTION_VIEW
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        putExtra("wear_surface", surface)
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        val pending = PendingIntent.getActivity(
            context,
            surface.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        startActivityAndCollapse(pending)
    } else {
        @Suppress("DEPRECATION")
        startActivityAndCollapse(intent)
    }
}
