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
    private const val STRONG_NAME = "blocklist-strong.txt"
    private const val MERGED_NAME = "blocklist-merged.txt"
    private const val ALLOWLIST_NAME = "allowlist.txt"

    /** Date of the list bundled in the APK (18 Dec 2026). */
    const val BUNDLED_LIST_DATE_MILLIS = 1797552000000L

    private const val UPDATE_URL =
        "https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts"

    /**
     * Optional stronger list: StevenBlack "alternates" (fakenews +
     * gambling + porn + social), same MIT license as the base list. It is
     * NOT bundled in the APK; it downloads only when the user turns on
     * "Bloqueo fuerte", so no GPL list ever ships inside the BSD app.
     */
    private const val STRONG_URL =
        "https://raw.githubusercontent.com/StevenBlack/hosts/master/" +
            "alternates/fakenews-gambling-porn-social/hosts"
    private const val MIN_STRONG_DOMAINS = 100_000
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
            arrayOf(effectiveBlocklistFile(context), allowlistFile(context))
        } catch (e: Throwable) {
            Log.w(TAG, "ad block list not ready, continuing without it", e)
            null
        }
    }

    fun strongListFile(context: Context): File = File(dir(context), STRONG_NAME)

    fun strongListReady(context: Context): Boolean =
        strongListFile(context).let { it.exists() && it.length() > 0 }

    /**
     * The list the tunnel reads: base list, or base + strong merged when
     * "Bloqueo fuerte" is on and its download already arrived.
     */
    @Synchronized
    private fun effectiveBlocklistFile(context: Context): File {
        val base = blocklistFile(context)
        if (!Prefs.blockAdsStrong || !strongListReady(context)) return base
        val merged = File(dir(context), MERGED_NAME)
        val newest = maxOf(base.lastModified(), strongListFile(context).lastModified())
        if (merged.exists() && merged.length() > 0 && merged.lastModified() >= newest) {
            return merged
        }
        val domains = sortedSetOf<String>()
        for (file in listOf(base, strongListFile(context))) {
            file.bufferedReader().useLines { lines ->
                for (line in lines) {
                    val d = line.trim().lowercase(Locale.ROOT)
                    if (d.contains('.') && !d.startsWith("#")) domains.add(d)
                }
            }
        }
        domains.addAll(DOH_DOMAINS)
        merged.writeText(domains.joinToString("\n", postfix = "\n"))
        return merged
    }

    /**
     * Downloads the optional strong list. Through Tor when its port is
     * known, direct only when Tor is off. Blocking I/O: background thread.
     * Returns true when the list is ready to apply on reconnect.
     */
    fun downloadStrongList(context: Context, socksPort: Int): Boolean {
        if (strongListReady(context)) return true
        return try {
            val proxy = if (socksPort > 0) {
                Proxy(Proxy.Type.SOCKS, InetSocketAddress("127.0.0.1", socksPort))
            } else {
                Proxy.NO_PROXY
            }
            val conn = URL(STRONG_URL).openConnection(proxy) as HttpURLConnection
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
            if (domains.size < MIN_STRONG_DOMAINS) {
                Log.w(TAG, "strong list too small (${domains.size}), discarding")
                return false
            }
            val tmp = File(dir(context), "$STRONG_NAME.tmp")
            tmp.writeText(
                "# NeblixVPN lista fuerte opcional\n" +
                    "# StevenBlack/hosts alternates, licencia MIT, " +
                    "Copyright (c) Steven Black\n" +
                    domains.joinToString("\n", postfix = "\n")
            )
            val target = strongListFile(context)
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            Log.d(TAG, "strong list downloaded: ${domains.size} domains")
            true
        } catch (e: Throwable) {
            Log.w(TAG, "strong list download failed", e)
            false
        }
    }

    /**
     * Blocked domains today with counts, newest activity merged from the
     * native ring buffer. Stored only on the phone, capped, cleared daily.
     */
    @Synchronized
    fun blockedHistoryToday(): List<Pair<String, Long>> {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            .format(Calendar.getInstance().time)
        if (Prefs.blockedHistoryDay != today) {
            Prefs.blockedHistoryDay = today
            Prefs.blockedHistory = ""
            // Keep the native sequence cursor so old entries are not
            // re-counted into the new day.
        }
        val counts = linkedMapOf<String, Long>()
        for (line in Prefs.blockedHistory.lines()) {
            val parts = line.split("\t")
            if (parts.size == 2) {
                counts[parts[0]] = parts[1].toLongOrNull() ?: 0L
            }
        }
        try {
            val raw = TProxyService.TProxyGetBlockedDomains()
            var lastSeq = Prefs.blockedHistorySeq
            var changed = false
            if (!raw.isNullOrEmpty()) {
                for (line in raw.lines()) {
                    val sep = line.indexOf(' ')
                    if (sep <= 0) continue
                    val seq = line.substring(0, sep).toLongOrNull() ?: continue
                    val domain = line.substring(sep + 1).trim()
                    if (seq <= lastSeq || domain.isEmpty()) continue
                    lastSeq = seq
                    counts[domain] = (counts[domain] ?: 0L) + 1
                    changed = true
                }
            }
            if (changed) {
                Prefs.blockedHistorySeq = lastSeq
                val capped = counts.entries
                    .sortedByDescending { it.value }
                    .take(100)
                Prefs.blockedHistory = capped.joinToString("\n") {
                    "${it.key}\t${it.value}"
                }
                return capped.map { it.key to it.value }
            }
        } catch (_: Throwable) {
            // Native history unavailable (tunnel never ran): show stored.
        }
        return counts.entries.sortedByDescending { it.value }
            .map { it.key to it.value }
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
