package org.torproject.android.util

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import org.json.JSONObject
import org.torproject.android.BuildConfig
import org.torproject.android.R
import java.net.HttpURLConnection
import java.net.URL

/**
 * NeblixVPN update notices without a push server.
 *
 * Checks the public GitHub Releases API for bsolutionrd/NeblixVPN on app
 * open, from an inexact alarm every six hours (rescheduled on boot and on
 * app open), and while OrbotService is alive. A newer release produces one
 * notification per version, outside the app; tapping it opens the APK
 * download. The available version is also stored so the home screen can
 * show an in-app banner.
 */
object UpdateChecker {
    private const val TAG = "UpdateChecker"
    private const val LATEST_RELEASE_URL =
        "https://api.github.com/repos/bsolutionrd/NeblixVPN/releases/latest"
    private const val CHANNEL_ID = "neblix_updates"
    private const val NOTIFICATION_ID = 1101
    private const val ALARM_REQUEST_CODE = 1102
    private const val CHECK_INTERVAL_MS = 6L * 60 * 60 * 1000
    private const val MIN_CHECK_GAP_MS = 30L * 60 * 1000

    data class UpdateInfo(
        val version: String,
        val downloadUrl: String,
        val sizeBytes: Long = 0L,
        val sha256: String = "",
        val notes: String = ""
    )

    /** Intent extra: open the in-app update flow on launch. */
    const val EXTRA_OPEN_UPDATE = "neblix_open_update"

    /** Schedules the periodic check. Safe to call repeatedly. */
    fun schedulePeriodicCheck(context: Context) {
        try {
            val alarmManager =
                context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val pendingIntent = alarmPendingIntent(context)
            alarmManager.setInexactRepeating(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                SystemClock.elapsedRealtime() + CHECK_INTERVAL_MS,
                CHECK_INTERVAL_MS,
                pendingIntent
            )
        } catch (e: Throwable) {
            Log.w(TAG, "could not schedule update check", e)
        }
    }

    fun cancelPeriodicCheck(context: Context) {
        try {
            val alarmManager =
                context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            alarmManager.cancel(alarmPendingIntent(context))
        } catch (e: Throwable) {
            Log.w(TAG, "could not cancel update check", e)
        }
    }

    private fun alarmPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, UpdateCheckReceiver::class.java)
        return PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /**
     * Blocking network check: call from a background thread.
     * Returns the newer update, or null when up to date / check skipped.
     */
    fun checkNow(context: Context, force: Boolean = false): UpdateInfo? {
        Prefs.setContext(context.applicationContext)
        if (!Prefs.notifyUpdates) return null
        val now = System.currentTimeMillis()
        if (!force && now - Prefs.lastUpdateCheckMillis < MIN_CHECK_GAP_MS) {
            return storedUpdate()
        }
        Prefs.lastUpdateCheckMillis = now
        val info = try {
            fetchLatestRelease()
        } catch (e: Throwable) {
            Log.w(TAG, "update check failed", e)
            null
        } ?: return storedUpdate()

        if (!isNewer(info.version, BuildConfig.VERSION_NAME)) {
            Prefs.availableUpdateVersion = ""
            Prefs.availableUpdateUrl = ""
            Prefs.availableUpdateSize = 0L
            Prefs.availableUpdateSha256 = ""
            Prefs.availableUpdateNotes = ""
            return null
        }
        Prefs.availableUpdateVersion = info.version
        Prefs.availableUpdateUrl = info.downloadUrl
        Prefs.availableUpdateSize = info.sizeBytes
        Prefs.availableUpdateSha256 = info.sha256
        Prefs.availableUpdateNotes = info.notes
        if (Prefs.notifiedUpdateVersion != info.version) {
            if (showNotification(context, info)) {
                Prefs.notifiedUpdateVersion = info.version
            }
        }
        return info
    }

    /** Update found by an earlier check, if it is still newer. */
    fun storedUpdate(): UpdateInfo? {
        val version = Prefs.availableUpdateVersion
        val url = Prefs.availableUpdateUrl
        if (version.isBlank() || url.isBlank()) return null
        if (!isNewer(version, BuildConfig.VERSION_NAME)) return null
        return UpdateInfo(
            version, url, Prefs.availableUpdateSize,
            Prefs.availableUpdateSha256, Prefs.availableUpdateNotes
        )
    }

    private fun fetchLatestRelease(): UpdateInfo? {
        val conn = URL(LATEST_RELEASE_URL).openConnection() as HttpURLConnection
        conn.connectTimeout = 15_000
        conn.readTimeout = 15_000
        conn.setRequestProperty("Accept", "application/vnd.github+json")
        conn.setRequestProperty("User-Agent", "NeblixVPN/${BuildConfig.VERSION_NAME}")
        if (conn.responseCode != HttpURLConnection.HTTP_OK) return null
        val body = conn.inputStream.bufferedReader().use { it.readText() }
        val json = JSONObject(body)
        if (json.optBoolean("draft") || json.optBoolean("prerelease")) return null
        val tag = json.optString("tag_name").trim().removePrefix("v")
        if (tag.isBlank()) return null
        var downloadUrl = ""
        var sizeBytes = 0L
        var sha256 = ""
        val assets = json.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name")
                if (name.endsWith(".apk", ignoreCase = true)) {
                    downloadUrl = asset.optString("browser_download_url")
                    sizeBytes = asset.optLong("size", 0L)
                    // GitHub asset digest looks like "sha256:<hex>".
                    sha256 = asset.optString("digest")
                        .removePrefix("sha256:").trim().lowercase()
                    break
                }
            }
        }
        if (downloadUrl.isBlank()) return null
        // Release notes shown as "Novedades" in the update dialog.
        val notes = json.optString("body").trim().take(4000)
        return UpdateInfo(tag, downloadUrl, sizeBytes, sha256, notes)
    }

    /** Compares dotted numeric versions: "1.2.0" is newer than "1.1.9". */
    fun isNewer(candidate: String, current: String): Boolean {
        fun parts(version: String): List<Int> =
            version.trim().removePrefix("v")
                .split(".", "-", "_")
                .mapNotNull { it.filter(Char::isDigit).toIntOrNull() }
        val a = parts(candidate)
        val b = parts(current)
        if (a.isEmpty()) return false
        for (i in 0 until maxOf(a.size, b.size)) {
            val av = a.getOrElse(i) { 0 }
            val bv = b.getOrElse(i) { 0 }
            if (av != bv) return av > bv
        }
        return false
    }

    private fun showNotification(context: Context, info: UpdateInfo): Boolean {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.neblix_update_channel),
                NotificationManager.IMPORTANCE_DEFAULT
            )
            manager.createNotificationChannel(channel)
        }
        // NeblixVPN 1.1.7: tapping opens the in-app update flow, never
        // the browser.
        val openIntent = Intent(
            context, org.torproject.android.OrbotActivity::class.java
        ).putExtra(EXTRA_OPEN_UPDATE, true)
            .addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
        val contentIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_neblix)
            .setLargeIcon(org.torproject.android.service.Notifications.neblixLargeIcon(context))
            .setContentTitle(context.getString(R.string.neblix_update_title))
            .setContentText(
                context.getString(R.string.neblix_update_text, info.version)
            )
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    context.getString(R.string.neblix_update_text, info.version) +
                        if (info.notes.isNotBlank()) "\n\n" + info.notes else ""
                )
            )
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        return try {
            manager.notify(NOTIFICATION_ID, notification)
            true
        } catch (e: SecurityException) {
            Log.w(TAG, "notification permission not granted", e)
            false
        }
    }

}

class UpdateCheckReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pending = goAsync()
        val appContext = context.applicationContext
        Thread {
            try {
                UpdateChecker.checkNow(appContext)
            } finally {
                pending.finish()
            }
        }.start()
    }
}
