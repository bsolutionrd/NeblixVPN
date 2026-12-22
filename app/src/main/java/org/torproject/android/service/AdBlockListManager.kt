package org.torproject.android.service

import android.content.Context
import android.util.Log
import org.torproject.android.util.Prefs
import java.io.File
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * NeblixVPN ad blocking list handling.
 *
 * The list lives on the phone: a copy bundled in the APK (StevenBlack
 * unified, MIT) is written to filesDir on first use and refreshed weekly.
 * The native tunnel reads it at start; blocked domains get NXDOMAIN locally
 * and never reach Tor. No query ever leaves the phone for filtering.
 */
object AdBlockListManager {
    private const val TAG = "AdBlockListManager"
    private const val ASSET_NAME = "blocklist.txt"
    private const val DIR_NAME = "adblock"
    private const val BLOCKLIST_NAME = "blocklist.txt"
    private const val ALLOWLIST_NAME = "allowlist.txt"

    /** Date of the list bundled in the APK (18 Dec 2026). */
    const val BUNDLED_LIST_DATE_MILLIS = 1797552000000L

    private const val UPDATE_URL =
        "https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts"
    private const val UPDATE_INTERVAL_MILLIS = 7L * 24 * 60 * 60 * 1000
    private const val MIN_VALID_DOMAINS = 50_000

    /** Known DNS-over-HTTPS endpoints, blocked so apps use system DNS. */
    private val DOH_DOMAINS = listOf(
        "dns.google", "cloudflare-dns.com", "mozilla.cloudflare-dns.com",
        "chrome.cloudflare-dns.com", "dns.quad9.net", "doh.opendns.com",
        "dns.adguard-dns.com", "dns.nextdns.io", "doh.dns.sb",
        "dns.controld.com"
    )

    private fun dir(context: Context): File =
        File(context.filesDir, DIR_NAME).apply { mkdirs() }

    fun blocklistFile(context: Context): File = File(dir(context), BLOCKLIST_NAME)

    fun allowlistFile(context: Context): File = File(dir(context), ALLOWLIST_NAME)

    /** Date shown in the UI: last download, or the bundled list date. */
    fun listDateMillis(): Long =
        Prefs.adBlockListUpdatedAt.takeIf { it > 0 } ?: BUNDLED_LIST_DATE_MILLIS

    /**
     * Makes sure both list files exist and returns them for the tunnel
     * config, or null when ad blocking is off.
     */
    @JvmStatic
    @Synchronized
    fun prepareForVpn(context: Context): Array<File>? {
        if (!Prefs.blockAds) return null
        return try {
            ensureBundledList(context)
            writeAllowlist(context)
            arrayOf(blocklistFile(context), allowlistFile(context))
        } catch (e: Throwable) {
            Log.w(TAG, "ad block list not ready, continuing without it", e)
            null
        }
    }

    private fun ensureBundledList(context: Context) {
        val file = blocklistFile(context)
        if (file.exists() && file.length() > 0) return
        context.assets.open(ASSET_NAME).use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        }
        if (Prefs.adBlockListUpdatedAt == 0L) {
            Prefs.adBlockListUpdatedAt = BUNDLED_LIST_DATE_MILLIS
        }
    }

    private fun writeAllowlist(context: Context) {
        val domains = Prefs.adBlockAllowlist
            .map { it.trim().lowercase(Locale.ROOT).trimEnd('.') }
            .filter { it.contains('.') }
            .distinct()
        allowlistFile(context).writeText(
            domains.joinToString("\n", postfix = if (domains.isEmpty()) "" else "\n")
        )
    }

    /**
     * Downloads a fresh list when the current one is over a week old.
     * Goes through the Tor SOCKS proxy when its port is known, so the
     * request does not expose the real IP; direct only when Tor is off.
     * Runs blocking I/O: call from a background thread.
     */
    fun maybeUpdate(context: Context, socksPort: Int) {
        val last = listDateMillis()
        if (System.currentTimeMillis() - last < UPDATE_INTERVAL_MILLIS) return
        try {
            val proxy = if (socksPort > 0) {
                Proxy(Proxy.Type.SOCKS, InetSocketAddress("127.0.0.1", socksPort))
            } else {
                Proxy.NO_PROXY
            }
            val conn = URL(UPDATE_URL).openConnection(proxy) as HttpURLConnection
            conn.connectTimeout = 30_000
            conn.readTimeout = 60_000
            val domains = sortedSetOf<String>()
            conn.inputStream.bufferedReader().useLines { lines ->
                for (line in lines) {
                    val trimmed = line.trim()
                    if (trimmed.startsWith("0.0.0.0 ")) {
                        val domain = trimmed.split(Regex("\\s+")).getOrNull(1)
                            ?.lowercase(Locale.ROOT)?.trimEnd('.')
                        if (!domain.isNullOrEmpty() && domain.contains('.') &&
                            domain != "0.0.0.0"
                        ) {
                            domains.add(domain)
                        }
                    }
                }
            }
            if (domains.size < MIN_VALID_DOMAINS) {
                Log.w(TAG, "downloaded list too small (${domains.size}), keeping current")
                return
            }
            domains.addAll(DOH_DOMAINS)
            val dir = dir(context)
            val tmp = File(dir, "$BLOCKLIST_NAME.tmp")
            tmp.writeText(
                "# NeblixVPN lista de bloqueo de anuncios y rastreadores\n" +
                    "# Basada en StevenBlack/hosts (unified), licencia MIT, " +
                    "Copyright (c) Steven Black\n" +
                    domains.joinToString("\n", postfix = "\n")
            )
            val target = blocklistFile(context)
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            Prefs.adBlockListUpdatedAt = System.currentTimeMillis()
            Log.d(TAG, "block list updated: ${domains.size} domains")
        } catch (e: Throwable) {
            Log.w(TAG, "block list update failed, keeping current list", e)
        }
    }

    /**
     * Blocked count for today. The native counter resets with the tunnel,
     * so deltas are accumulated per calendar day in preferences.
     */
    fun blockedToday(): Long {
        val native = try {
            TProxyService.TProxyGetBlockedCount()
        } catch (_: Throwable) {
            0L
        }
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            .format(Calendar.getInstance().time)
        if (Prefs.adBlockCountDay != today) {
            Prefs.adBlockCountDay = today
            Prefs.adBlockCountToday = 0L
            Prefs.adBlockCountLastNative = native
            return 0L
        }
        val last = Prefs.adBlockCountLastNative
        val delta = if (native >= last) native - last else native
        if (delta > 0) {
            Prefs.adBlockCountToday = Prefs.adBlockCountToday + delta
            Prefs.adBlockCountLastNative = native
        }
        return Prefs.adBlockCountToday
    }
}
