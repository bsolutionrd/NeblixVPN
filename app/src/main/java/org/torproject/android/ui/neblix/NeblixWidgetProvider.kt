package org.torproject.android.ui.neblix

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.widget.RemoteViews
import org.torproject.android.OrbotActivity
import org.torproject.android.R
import org.torproject.android.service.OrbotConstants
import org.torproject.android.service.OrbotService
import org.torproject.android.util.Prefs
import org.torproject.android.util.sendIntentToService
import org.torproject.jni.TorService

/**
 * NeblixVPN home-screen widget: logo, connection state, tap to connect or
 * disconnect. If the VPN is not prepared yet, the tap opens the app so the
 * system permission dialog can be shown there.
 */
class NeblixWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context, manager: AppWidgetManager, ids: IntArray
    ) {
        ids.forEach { updateWidget(context, manager, it) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_TOGGLE) {
            Prefs.setContext(context)
            if (Prefs.torOn) {
                Prefs.publicWifiAutoStarted = false
                context.sendIntentToService(TorService.ACTION_STOP)
            } else if (VpnService.prepare(context) == null) {
                Prefs.publicWifiAutoStarted = false
                Prefs.putUseVpn(true)
                context.sendIntentToService(
                    Intent(context, OrbotService::class.java)
                        .setAction(TorService.ACTION_START)
                        .putExtra(OrbotConstants.EXTRA_NOT_SYSTEM, true)
                )
            } else {
                context.startActivity(
                    Intent(context, OrbotActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
            refreshAll(context)
        }
    }

    companion object {
        const val ACTION_TOGGLE = "org.torproject.android.NEBLIX_WIDGET_TOGGLE"

        fun refreshAll(context: Context) {
            try {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(
                    ComponentName(context, NeblixWidgetProvider::class.java)
                )
                ids.forEach { updateWidget(context, manager, it) }
            } catch (_: Throwable) {
            }
        }

        private fun updateWidget(context: Context, manager: AppWidgetManager, id: Int) {
            Prefs.setContext(context)
            val on = Prefs.torOn
            val views = RemoteViews(context.packageName, R.layout.widget_neblix)
            views.setTextViewText(
                R.id.widgetState,
                context.getString(
                    if (on) R.string.neblix_widget_on else R.string.neblix_widget_off
                )
            )
            views.setTextColor(
                R.id.widgetState,
                context.getColor(if (on) R.color.neblix_accent else R.color.neblix_text_secondary)
            )
            val toggle = Intent(context, NeblixWidgetProvider::class.java)
                .setAction(ACTION_TOGGLE)
            views.setOnClickPendingIntent(
                R.id.widgetRoot,
                PendingIntent.getBroadcast(
                    context, id, toggle,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            manager.updateAppWidget(id, views)
        }
    }
}
