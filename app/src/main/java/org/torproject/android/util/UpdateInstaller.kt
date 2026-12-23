package org.torproject.android.util

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.content.FileProvider
import org.torproject.android.R
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * NeblixVPN in-app update (1.1.7): downloads the release APK from GitHub
 * inside the app with progress, verifies size and SHA-256 when the API
 * provides them, then hands the file to the system installer. Nothing
 * opens in the browser. Android always asks the user to confirm the
 * install; that step cannot be skipped.
 */
object UpdateInstaller {

    @Volatile
    private var cancelled = false

    private fun apkFile(activity: Activity, info: UpdateChecker.UpdateInfo): File {
        val dir = File(activity.cacheDir, "updates").apply { mkdirs() }
        return File(dir, "NeblixVPN-${info.version}.apk")
    }

    /** True when a previously downloaded APK is complete and verified. */
    private fun isReady(file: File, info: UpdateChecker.UpdateInfo): Boolean {
        if (!file.exists() || file.length() == 0L) return false
        if (info.sizeBytes > 0 && file.length() != info.sizeBytes) return false
        if (info.sha256.isNotBlank() && sha256(file) != info.sha256) return false
        return true
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun show(activity: Activity, info: UpdateChecker.UpdateInfo) {
        if (activity.isFinishing || activity.isDestroyed) return
        val view = LayoutInflater.from(activity)
            .inflate(R.layout.dialog_neblix_update, null)
        val title = view.findViewById<TextView>(R.id.tvUpdateTitle)
        val text = view.findViewById<TextView>(R.id.tvUpdateText)
        val progress = view.findViewById<ProgressBar>(R.id.progressUpdate)
        val percent = view.findViewById<TextView>(R.id.tvUpdatePercent)
        val primary = view.findViewById<Button>(R.id.btnUpdatePrimary)
        val secondary = view.findViewById<Button>(R.id.btnUpdateSecondary)
        title.text = activity.getString(R.string.neblix_update_dialog_title, info.version)
        val newsScroll = view.findViewById<View>(R.id.scrollUpdateNews)
        val news = view.findViewById<TextView>(R.id.tvUpdateNews)
        news.text = info.notes.ifBlank {
            activity.getString(R.string.neblix_update_news_empty)
        }
        // Cap the notes area so long release notes scroll inside.
        newsScroll.post {
            val maxHeight = (220 * activity.resources.displayMetrics.density).toInt()
            if (newsScroll.height > maxHeight) {
                newsScroll.layoutParams = newsScroll.layoutParams.apply {
                    height = maxHeight
                }
            }
        }

        val dialog = AlertDialog.Builder(activity)
            .setView(view)
            .setCancelable(false)
            .create()

        val file = apkFile(activity, info)

        fun showReady() {
            progress.visibility = View.GONE
            percent.visibility = View.GONE
            text.text = activity.getString(R.string.neblix_update_ready)
            primary.text = activity.getString(R.string.neblix_update_install_now)
            primary.isEnabled = true
            secondary.text = activity.getString(R.string.neblix_update_later)
            secondary.isEnabled = true
            primary.setOnClickListener { install(activity, file, dialog) }
            secondary.setOnClickListener { dialog.dismiss() }
        }

        fun showError(messageRes: Int) {
            progress.visibility = View.GONE
            percent.visibility = View.GONE
            text.text = activity.getString(messageRes)
            primary.text = activity.getString(R.string.neblix_update_retry)
            primary.isEnabled = true
            secondary.text = activity.getString(R.string.neblix_update_close)
            secondary.isEnabled = true
            primary.setOnClickListener { startDownload(activity, info, file, dialog, progress, percent, text, primary, secondary, ::showReady, ::showError) }
            secondary.setOnClickListener { dialog.dismiss() }
        }

        primary.isEnabled = false
        secondary.text = activity.getString(R.string.neblix_update_later)
        secondary.setOnClickListener { dialog.dismiss() }
        Thread {
            val ready = try {
                isReady(file, info)
            } catch (_: Throwable) {
                false
            }
            activity.runOnUiThread {
                if (!dialog.isShowing || activity.isFinishing) {
                    return@runOnUiThread
                }
                if (ready) {
                    showReady()
                } else {
                    primary.isEnabled = true
                    primary.text = activity.getString(R.string.neblix_update_now)
                    primary.setOnClickListener {
                        startDownload(activity, info, file, dialog, progress, percent, text, primary, secondary, ::showReady, ::showError)
                    }
                }
            }
        }.start()
        primary.text = activity.getString(R.string.neblix_update_now)
        dialog.show()
    }

    private fun startDownload(
        activity: Activity,
        info: UpdateChecker.UpdateInfo,
        file: File,
        dialog: AlertDialog,
        progress: ProgressBar,
        percent: TextView,
        text: TextView,
        primary: Button,
        secondary: Button,
        onReady: () -> Unit,
        onError: (Int) -> Unit
    ) {
        cancelled = false
        progress.visibility = View.VISIBLE
        progress.progress = 0
        percent.visibility = View.VISIBLE
        percent.text = activity.getString(R.string.neblix_update_downloading, 0)
        text.text = activity.getString(R.string.neblix_update_dialog_text)
        primary.isEnabled = false
        secondary.text = activity.getString(R.string.neblix_update_cancel)
        secondary.isEnabled = true
        secondary.setOnClickListener {
            cancelled = true
            dialog.dismiss()
        }

        Thread {
            var failure: Int? = null
            try {
                download(info, file) { pct ->
                    activity.runOnUiThread {
                        if (dialog.isShowing) {
                            progress.progress = pct
                            percent.text = activity.getString(
                                R.string.neblix_update_downloading, pct
                            )
                        }
                    }
                }
                if (!cancelled && !isReady(file, info)) {
                    file.delete()
                    failure = R.string.neblix_update_verify_failed
                }
            } catch (_: Throwable) {
                if (!cancelled) {
                    file.delete()
                    failure = R.string.neblix_update_failed
                }
            }
            if (cancelled) return@Thread
            activity.runOnUiThread {
                if (!dialog.isShowing || activity.isFinishing) return@runOnUiThread
                val error = failure
                if (error != null) onError(error) else onReady()
            }
        }.start()
    }

    /** Blocking download with redirects; reports percent when known. */
    private fun download(
        info: UpdateChecker.UpdateInfo,
        file: File,
        onProgress: (Int) -> Unit
    ) {
        var url = info.downloadUrl
        var conn: HttpURLConnection? = null
        // GitHub release downloads redirect to storage; follow manually
        // so the progress total stays the asset size from the API.
        for (hop in 0..5) {
            conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 20_000
            conn.readTimeout = 30_000
            conn.instanceFollowRedirects = false
            conn.setRequestProperty("User-Agent", "NeblixVPN")
            val code = conn.responseCode
            if (code in 300..399) {
                url = conn.getHeaderField("Location")
                    ?: throw IllegalStateException("redirect without location")
                conn.disconnect()
                conn = null
                continue
            }
            if (code != HttpURLConnection.HTTP_OK) {
                throw IllegalStateException("HTTP $code")
            }
            break
        }
        val connection = conn ?: throw IllegalStateException("too many redirects")
        val total = when {
            info.sizeBytes > 0 -> info.sizeBytes
            connection.contentLengthLong > 0 -> connection.contentLengthLong
            else -> 0L
        }
        val tmp = File(file.parentFile, file.name + ".part")
        connection.inputStream.use { input ->
            tmp.outputStream().use { output ->
                val buffer = ByteArray(64 * 1024)
                var done = 0L
                var lastPct = -1
                while (true) {
                    if (cancelled) throw IllegalStateException("cancelled")
                    val read = input.read(buffer)
                    if (read <= 0) break
                    output.write(buffer, 0, read)
                    done += read
                    if (total > 0) {
                        val pct = ((done * 100) / total).toInt().coerceIn(0, 100)
                        if (pct != lastPct) {
                            lastPct = pct
                            onProgress(pct)
                        }
                    }
                }
            }
        }
        if (file.exists()) file.delete()
        if (!tmp.renameTo(file)) {
            tmp.copyTo(file, overwrite = true)
            tmp.delete()
        }
        onProgress(100)
    }

    private fun install(activity: Activity, file: File, dialog: AlertDialog) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !activity.packageManager.canRequestPackageInstalls()
        ) {
            // Guide to the system setting; the downloaded APK stays
            // saved, so coming back and tapping again installs it.
            AlertDialog.Builder(activity)
                .setTitle(R.string.neblix_update_permission_title)
                .setMessage(R.string.neblix_update_permission_text)
                .setPositiveButton(R.string.neblix_update_permission_button) { _, _ ->
                    try {
                        activity.startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                Uri.parse("package:" + activity.packageName)
                            )
                        )
                    } catch (_: Throwable) {
                    }
                }
                .setNegativeButton(R.string.neblix_update_later, null)
                .show()
            return
        }
        try {
            val uri = FileProvider.getUriForFile(
                activity,
                activity.packageName + ".fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        Intent.FLAG_ACTIVITY_NEW_TASK
                )
            }
            activity.startActivity(intent)
            dialog.dismiss()
        } catch (_: Throwable) {
            android.widget.Toast.makeText(
                activity, R.string.neblix_update_failed,
                android.widget.Toast.LENGTH_LONG
            ).show()
        }
    }
}
