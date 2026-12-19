package com.example.core.system

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R

/**
 * Compact Home Screen widget showing live DockLink status and one-tap controls for
 * Touchpad, Air Mouse, Dock, Mirror, and Wake PC.
 */
class DockLinkWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { widgetId ->
            appWidgetManager.updateAppWidget(widgetId, buildRemoteViews(context))
        }
    }

    companion object {
        fun refreshAll(context: Context) {
            runCatching {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(
                    ComponentName(context, DockLinkWidgetProvider::class.java)
                )
                if (ids.isNotEmpty()) {
                    val views = buildRemoteViews(context)
                    ids.forEach { manager.updateAppWidget(it, views) }
                }
            }
        }

        private fun buildRemoteViews(context: Context): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_docklink)

            val statusText = when {
                DockLinkRuntimeStatus.isStreaming -> "Live Stream • ${DockLinkRuntimeStatus.activeModeLabel}"
                DockLinkRuntimeStatus.isWebHubRunning -> "Hub :${DockLinkRuntimeStatus.webHubPort}"
                DockLinkRuntimeStatus.isHidConnected -> "BT HID Connected"
                else -> "Ready"
            }
            views.setTextViewText(R.id.widget_status_text, statusText)

            views.setOnClickPendingIntent(
                R.id.widget_header,
                surfacePendingIntent(context, "dock", 100)
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_touchpad,
                surfacePendingIntent(context, "touchpad", 101)
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_air_mouse,
                surfacePendingIntent(context, "air_mouse", 102)
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_dock,
                surfacePendingIntent(context, "dock", 103)
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_mirror,
                surfacePendingIntent(context, "mirror", 104)
            )

            val wakeIntent = Intent(context, WakePcReceiver::class.java).apply {
                action = WakePcReceiver.ACTION_WAKE_PC
            }
            val wakePending = PendingIntent.getBroadcast(
                context,
                105,
                wakeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_btn_wake_pc, wakePending)

            return views
        }

        private fun surfacePendingIntent(
            context: Context,
            surface: String,
            requestCode: Int
        ): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra("wear_surface", surface)
            }
            return PendingIntent.getActivity(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
