package org.torproject.android.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.core.content.ContextCompat
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationCompat
import org.torproject.android.R
import org.torproject.android.util.Prefs
import org.torproject.jni.TorService

object
Notifications {
    @JvmStatic
    @RequiresApi(api = Build.VERSION_CODES.O)
    fun createCamoflaugeableNotificationChannel(
        context: Context,
        channelId: String,
        channelName: Int
    ) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val appName = if (!Prefs.isCamoEnabled)
            context.getString(channelName)
        else
            Prefs.camoAppDisplayName
        val channelDescription = if (!Prefs.isCamoEnabled)
            context.getString(R.string.app_description)
        else
            Prefs.camoAppDisplayName
        manager.createNotificationChannel(
            NotificationChannel(
                channelId,
                appName,
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = channelDescription
                enableLights(false)
                enableVibration(false)
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_SECRET
            })
    }

    @JvmStatic
    fun configureCamoNotification(notifyBuilder: NotificationCompat.Builder) {
        notifyBuilder
            .setContentTitle(Prefs.camoAppDisplayName)
            .setContentText(null)
            .setSubText(null)
            .setSmallIcon(R.drawable.ic_generic_info)
            .setProgress(0, 0, false)
            .setContentIntent(null)
    }

    @JvmStatic
    fun getNotificationTitleForStatus(context: Context, torStatus: String): String {
        if (torStatus == TorService.STATUS_STARTING)
            return context.getString(R.string.status_starting_up)
        else if (torStatus == TorService.STATUS_ON)
            return context.getString(R.string.status_activated)
        return context.getString(R.string.status_disabled)
    }

    @JvmStatic
    fun getVpnSessionName(context: Context): String {
        return if (Prefs.isCamoEnabled) {
            Prefs.camoAppDisplayName ?: ""
        } else context.getString(R.string.orbot_vpn)
    }

    /**
     * NeblixVPN logo (option C) as notification large icon: the real
     * launcher foreground arcs over the brand navy background.
     */
    @JvmStatic
    fun neblixLargeIcon(context: Context): Bitmap {
        val size = 192
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.parseColor("#0B1220"))
        ContextCompat.getDrawable(context, R.drawable.ic_launcher_foreground)?.let { logo ->
            logo.setBounds(0, 0, size, size)
            logo.draw(canvas)
        }
        return bitmap
    }

    const val ORBOT_SERVICE_NOTIFICATION_CHANNEL = "orbot_channel_1"
}