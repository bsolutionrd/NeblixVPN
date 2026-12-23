package org.torproject.android.util

import android.content.ContentResolver
import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import org.torproject.android.Regionalization
import org.torproject.android.service.OrbotConstants
import org.torproject.android.service.circumvention.Transport
import org.torproject.android.service.tor.ShadowSocks
import java.net.URI
import java.net.URISyntaxException
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds

object Prefs {
    private const val PREF_BRIDGES_LIST = "pref_bridges_list"
    private const val PREF_BLOCK_ADS = "pref_block_ads"
    private const val PREF_ADBLOCK_ALLOWLIST = "pref_adblock_allowlist"
    private const val PREF_ADBLOCK_UPDATED_AT = "pref_adblock_updated_at"
    private const val PREF_ADBLOCK_COUNT_DAY = "pref_adblock_count_day"
    private const val PREF_ADBLOCK_COUNT_TODAY = "pref_adblock_count_today"
    private const val PREF_ADBLOCK_COUNT_LAST_NATIVE = "pref_adblock_count_last_native"
    private const val PREF_NOTIFY_UPDATES = "pref_notify_updates"
    private const val PREF_SHOW_NOTIFICATION = "pref_neblix_show_notification"
    private const val PREF_NEBLIX_THEME = "pref_neblix_theme"
    private const val PREF_UPDATE_AVAILABLE_NOTES = "pref_update_available_notes"
    private const val PREF_UPDATE_AVAILABLE_SIZE = "pref_update_available_size"
    private const val PREF_UPDATE_AVAILABLE_SHA256 = "pref_update_available_sha256"
    private const val PREF_PUBLIC_WIFI = "pref_neblix_public_wifi"
    private const val PREF_PUBLIC_WIFI_AUTO = "pref_neblix_public_wifi_auto"
    private const val PREF_FAVORITE_EXIT = "pref_neblix_favorite_exit"
    private const val PREF_RECENT_EXITS = "pref_neblix_recent_exits"
    private const val PREF_BLOCK_ADS_STRONG = "pref_neblix_block_ads_strong"
    private const val PREF_CONNECTED_SINCE = "pref_neblix_connected_since"
    private const val PREF_TOR_ON = "pref_neblix_tor_on"
    private const val PREF_BLOCKED_HISTORY = "pref_neblix_blocked_history"
    private const val PREF_BLOCKED_HISTORY_DAY = "pref_neblix_blocked_history_day"
    private const val PREF_BLOCKED_HISTORY_SEQ = "pref_neblix_blocked_history_seq"
    private const val PREF_UPDATE_LAST_CHECK = "pref_update_last_check"
    private const val PREF_UPDATE_NOTIFIED_VERSION = "pref_update_notified_version"
    private const val PREF_UPDATE_AVAILABLE_VERSION = "pref_update_available_version"
    private const val PREF_UPDATE_AVAILABLE_URL = "pref_update_available_url"
    const val PREF_BRIDGE_COUNTRY = "pref_bridge_country"
    const val PREF_DEFAULT_LOCALE = "pref_default_locale"
    private const val PREF_DETECT_ROOT = "pref_detect_root"
    private const val PREF_ENABLE_LOGGING = "pref_enable_logging"
    private const val PREF_START_ON_BOOT = "pref_start_boot"
    const val PREF_OPEN_PROXY_ON_ALL_INTERFACES = "pref_open_proxy_on_all_interfaces"
    private const val PREF_USE_VPN = "pref_vpn"
    private const val PREF_LAST_SNOWFLAKE_QUALITY_CHECK = "pref_last_snowflake_quality_check"
    private const val PREF_EXIT_NODES = "pref_exit_nodes"
    private const val PREF_BE_A_SNOWFLAKE = "pref_be_a_snowflake"
    private const val PREF_SHOW_SNOWFLAKE_MSG = "pref_show_snowflake_proxy_msg"
    const val PREF_BE_A_SNOWFLAKE_LIMIT_WIFI = "pref_be_a_snowflake_limit_wifi"
    const val PREF_BE_A_SNOWFLAKE_LIMIT_CHARGING = "pref_be_a_snowflake_limit_charing"
    const val PREF_LAST_SNOWFLAKE_NAT_TYPE = "pref_snowflake_last_nat"
    const val PREF_LAST_SNOWFLAKE_ACTIVE = "pref_is_snowflake_running"
    private const val PREF_SNOWFLAKE_UPNP_PORTS = "pref_snowflake_upnp_ports"

    private const val PREF_USE_SMART_CONNECT = "pref_use_smart_connect"
    private const val PREF_SMART_CONNECT_TIMEOUT = "pref_smart_connect_timeout"

    private const val PREF_POWER_USER_MODE = "pref_power_user"

    private const val PREF_SNOWFLAKES_SERVED_COUNT = "pref_snowflakes_served"
    private const val PREF_SNOWFLAKES_SERVED_COUNT_WEEKLY = "pref_snowflakes_served_weekly"
    private const val PREF_SNOWFLAKES_SERVED_WEEK_TIMESTAMP = "pref_snowflakes_served_week"

    private const val PREF_CURRENT_VERSION = "pref_current_version"

    const val PREF_CAMO_APP_PACKAGE = "pref_key_camo_app"
    private const val PREF_CAMO_APP_DISPLAY_NAME = "pref_key_camo_app_display_name"
    private const val PREF_CAMO_APP_ALT_ICON_INDEX = "pref_key_camo_alticon"
    const val PREF_REQUIRE_PASSWORD = "pref_require_password"
    const val PREF_DISALLOW_BIOMETRIC_AUTH = "pref_auth_no_biometrics"

    private const val PREF_CONNECTION_PATHWAY = "pref_connection_pathway"

    const val PREF_SECURE_WINDOW_FLAG: String = "pref_flag_secure"

    private const val PREF_POWER_BATTERY_DIALOG_HIDE = "hide_battery_opt_dialog"
    const val PREF_ORBOT_SERVICE_LOG = "pref_orbotservice_log"


    const val PREF_REACHABLE_ADDRESSES = "pref_reachable_addresses"
    const val PREF_REACHABLE_ADDRESSES_PORTS = "pref_reachable_addresses_ports"

    private const val PREF_DNSPORT = "pref_dnsport"
    const val PREF_HTTP = "pref_http"
    const val PREF_SOCKS = "pref_socks"
    private const val PREF_TRANSPORT = "pref_transport"

    private const val PREF_ISOLATE_DEST = "pref_isolate_dest"
    private const val PREF_ISOLATE_PORT = "pref_isolate_port"
    private const val PREF_ISOLATE_PROTOCOL = "pref_isolate_protocol"
    private const val PREF_ISOLATE_KEEP_ALIVE = "pref_isolate_keep_alive"

    private const val PREF_CONNECTION_PADDING = "pref_connection_padding"
    private const val PREF_REDUCED_CONNECTION_PADDING = "pref_reduced_connection_padding"
    private const val PREF_CIRCUIT_PADDING = "pref_circuit_padding"
    private const val PREF_REDUCED_CIRCUIT_PADDING = "pref_reduced_circuit_padding"

    private const val PREF_PREFER_IPV6 = "pref_prefer_ipv6"
    private const val PREF_DISABLE_IPV4 = "pref_disable_ipv4"

    const val PREF_PROXY_HOST = "pref_proxy_host"
    const val PREF_SHADOW_SOCKS_PROXY = "pref_proxy_ss"
    const val PREF_PROXY_TYPE = "pref_proxy_type"
    const val PREF_PROXY_USERNAME = "pref_proxy_username"
    const val PREF_PROXY_PASSWORD = "pref_proxy_password"
    const val PREF_PROXY_PORT = "pref_proxy_port"

    const val PREF_CUSTOM_TORRC = "pref_custom_torrc"

    const val PREF_PERSISTENT_NOTIFICATIONS = "pref_persistent_notifications"
    const val PREF_KEY_CAMO_DIALOG = "pref_key_camo_dialog"

    private var cr: ContentResolver? = null

    var currentVersionForUpdate: Int
        get() = cr?.getPrefInt(PREF_CURRENT_VERSION) ?: 0
        set(version) = cr?.putPref(PREF_CURRENT_VERSION, version) ?: Unit


    private const val PREF_REINSTALL_GEOIP = "pref_geoip"

    @JvmStatic
    var isGeoIpReinstallNeeded: Boolean
        get() = cr?.getPrefBoolean(PREF_REINSTALL_GEOIP) ?: true
        set(value) = cr?.putPref(PREF_REINSTALL_GEOIP, value) ?: Unit

    @JvmStatic
    fun setContext(context: Context?) {
        if (cr == null) {
            cr = context?.contentResolver
        }
    }

    @JvmStatic
    var bridgesList: List<String>
        get() {
            return cr?.getPrefString(PREF_BRIDGES_LIST)
                ?.split("\n")
                ?.filter { it.isNotBlank() }
                ?.map { it.trim() }
                ?: emptyList()
        }
        set(value) {
            cr?.putPref(
                PREF_BRIDGES_LIST,
                value.filter { it.isNotBlank() }.joinToString("\n") { it.trim() })
        }

    /** NeblixVPN ad blocking, on by default. */
    @JvmStatic
    var blockAds: Boolean
        get() = cr?.getPrefBoolean(PREF_BLOCK_ADS, true) ?: true
        set(value) = cr?.putPref(PREF_BLOCK_ADS, value) ?: Unit

    /** Domains the user allowed even though they are on the block list. */
    var adBlockAllowlist: List<String>
        get() = cr?.getPrefString(PREF_ADBLOCK_ALLOWLIST)
            ?.split("\n")?.filter { it.isNotBlank() } ?: emptyList()
        set(value) = cr?.putPref(
            PREF_ADBLOCK_ALLOWLIST,
            value.filter { it.isNotBlank() }.joinToString("\n")
        ) ?: Unit

    /** When the downloaded block list was last replaced (epoch millis). */
    var adBlockListUpdatedAt: Long
        get() = cr?.getPrefLong(PREF_ADBLOCK_UPDATED_AT) ?: 0L
        set(value) = cr?.putPref(PREF_ADBLOCK_UPDATED_AT, value) ?: Unit

    var adBlockCountDay: String
        get() = cr?.getPrefString(PREF_ADBLOCK_COUNT_DAY) ?: ""
        set(value) = cr?.putPref(PREF_ADBLOCK_COUNT_DAY, value) ?: Unit

    var adBlockCountToday: Long
        get() = cr?.getPrefLong(PREF_ADBLOCK_COUNT_TODAY) ?: 0L
        set(value) = cr?.putPref(PREF_ADBLOCK_COUNT_TODAY, value) ?: Unit

    var adBlockCountLastNative: Long
        get() = cr?.getPrefLong(PREF_ADBLOCK_COUNT_LAST_NATIVE) ?: 0L
        set(value) = cr?.putPref(PREF_ADBLOCK_COUNT_LAST_NATIVE, value) ?: Unit

    /** NeblixVPN: auto-connect only on open wifi networks. */
    var publicWifiOnly: Boolean
        get() = cr?.getPrefBoolean(PREF_PUBLIC_WIFI) ?: false
        set(value) = cr?.putPref(PREF_PUBLIC_WIFI, value) ?: Unit

    /** True when the current connection was started by public-wifi mode. */
    var publicWifiAutoStarted: Boolean
        get() = cr?.getPrefBoolean(PREF_PUBLIC_WIFI_AUTO) ?: false
        set(value) = cr?.putPref(PREF_PUBLIC_WIFI_AUTO, value) ?: Unit

    /** NeblixVPN favorite exit country code, empty when none. */
    var favoriteExit: String
        get() = cr?.getPrefString(PREF_FAVORITE_EXIT) ?: ""
        set(value) = cr?.putPref(PREF_FAVORITE_EXIT, value) ?: Unit

    /** NeblixVPN recent exit country codes, newest first, max 5. */
    var recentExits: List<String>
        get() = cr?.getPrefString(PREF_RECENT_EXITS)
            ?.split(",")?.filter { it.isNotBlank() } ?: emptyList()
        set(value) = cr?.putPref(
            PREF_RECENT_EXITS, value.filter { it.isNotBlank() }.distinct().take(5).joinToString(",")
        ) ?: Unit

    /** NeblixVPN stronger ad blocking, off by default. */
    var blockAdsStrong: Boolean
        get() = cr?.getPrefBoolean(PREF_BLOCK_ADS_STRONG) ?: false
        set(value) = cr?.putPref(PREF_BLOCK_ADS_STRONG, value) ?: Unit

    /** Epoch millis when Tor last reached ON, 0 when off. */
    @JvmStatic
    var connectedSinceMillis: Long
        get() = cr?.getPrefLong(PREF_CONNECTED_SINCE) ?: 0L
        set(value) = cr?.putPref(PREF_CONNECTED_SINCE, value) ?: Unit

    @JvmStatic
    var torOn: Boolean
        get() = cr?.getPrefBoolean(PREF_TOR_ON) ?: false
        set(value) = cr?.putPref(PREF_TOR_ON, value) ?: Unit

    /** Blocked-domain history for today: "domain\tcount" lines, local only. */
    var blockedHistory: String
        get() = cr?.getPrefString(PREF_BLOCKED_HISTORY) ?: ""
        set(value) = cr?.putPref(PREF_BLOCKED_HISTORY, value) ?: Unit

    var blockedHistoryDay: String
        get() = cr?.getPrefString(PREF_BLOCKED_HISTORY_DAY) ?: ""
        set(value) = cr?.putPref(PREF_BLOCKED_HISTORY_DAY, value) ?: Unit

    var blockedHistorySeq: Long
        get() = cr?.getPrefLong(PREF_BLOCKED_HISTORY_SEQ) ?: 0L
        set(value) = cr?.putPref(PREF_BLOCKED_HISTORY_SEQ, value) ?: Unit

    /** NeblixVPN update notices, on by default. */
    var notifyUpdates: Boolean
        get() = cr?.getPrefBoolean(PREF_NOTIFY_UPDATES, true) ?: true
        set(value) = cr?.putPref(PREF_NOTIFY_UPDATES, value) ?: Unit

    var lastUpdateCheckMillis: Long
        get() = cr?.getPrefLong(PREF_UPDATE_LAST_CHECK) ?: 0L
        set(value) = cr?.putPref(PREF_UPDATE_LAST_CHECK, value) ?: Unit

    /** Last version the user was already notified about (once per version). */
    var notifiedUpdateVersion: String
        get() = cr?.getPrefString(PREF_UPDATE_NOTIFIED_VERSION) ?: ""
        set(value) = cr?.putPref(PREF_UPDATE_NOTIFIED_VERSION, value) ?: Unit

    var availableUpdateVersion: String
        get() = cr?.getPrefString(PREF_UPDATE_AVAILABLE_VERSION) ?: ""
        set(value) = cr?.putPref(PREF_UPDATE_AVAILABLE_VERSION, value) ?: Unit

    var availableUpdateUrl: String
        get() = cr?.getPrefString(PREF_UPDATE_AVAILABLE_URL) ?: ""
        set(value) = cr?.putPref(PREF_UPDATE_AVAILABLE_URL, value) ?: Unit

    var availableUpdateSize: Long
        get() = cr?.getPrefLong(PREF_UPDATE_AVAILABLE_SIZE) ?: 0L
        set(value) = cr?.putPref(PREF_UPDATE_AVAILABLE_SIZE, value) ?: Unit

    var availableUpdateSha256: String
        get() = cr?.getPrefString(PREF_UPDATE_AVAILABLE_SHA256) ?: ""
        set(value) = cr?.putPref(PREF_UPDATE_AVAILABLE_SHA256, value) ?: Unit

    /** NeblixVPN theme: "oscuro" (default), "claro" or "cristal". */
    var neblixTheme: String
        get() = cr?.getPrefString(PREF_NEBLIX_THEME) ?: "oscuro"
        set(value) = cr?.putPref(PREF_NEBLIX_THEME, value) ?: Unit

    /** Release notes ("Novedades") of the available update. */
    var availableUpdateNotes: String
        get() = cr?.getPrefString(PREF_UPDATE_AVAILABLE_NOTES) ?: ""
        set(value) = cr?.putPref(PREF_UPDATE_AVAILABLE_NOTES, value) ?: Unit

    /** Permanent service notification, on by default (NeblixVPN 1.1.7). */
    @JvmStatic
    var showNotification: Boolean
        get() = cr?.getPrefBoolean(PREF_SHOW_NOTIFICATION, true) ?: true
        set(value) = cr?.putPref(PREF_SHOW_NOTIFICATION, value) ?: Unit

    var bridgeCountry: String?
        get() = cr?.getPrefString(PREF_BRIDGE_COUNTRY)
        set(value) {
            cr?.let {
                it.putPref(PREF_BRIDGE_COUNTRY, value)
                if (Regionalization.isKindnessModeDisabledForCountry()) {
                    beSnowflakeProxy = false
                    snowflakeNeedsQualityCheck = true
                }
            }
        }

    @JvmStatic
    var defaultLocale: String
        get() = cr?.getPrefString(PREF_DEFAULT_LOCALE) ?: Locale.getDefault().language
        set(value) = cr?.putPref(PREF_DEFAULT_LOCALE, value) ?: Unit

    fun detectRoot(): Boolean {
        return cr?.getPrefBoolean(PREF_DETECT_ROOT, true) ?: true
    }

    var beSnowflakeProxy: Boolean
        get() = cr?.getPrefBoolean(PREF_BE_A_SNOWFLAKE) ?: false
        set(value) = cr?.putPref(PREF_BE_A_SNOWFLAKE, value) ?: Unit

    fun showSnowflakeProxyToast(): Boolean {
        return cr?.getPrefBoolean(PREF_SHOW_SNOWFLAKE_MSG) ?: false
    }

    fun setBeSnowflakeProxyLimitWifi(beSnowflakeProxy: Boolean) {
        cr?.putPref(PREF_BE_A_SNOWFLAKE_LIMIT_WIFI, beSnowflakeProxy)
    }

    fun setBeSnowflakeProxyLimitCharging(beSnowflakeProxy: Boolean) {
        cr?.putPref(PREF_BE_A_SNOWFLAKE_LIMIT_CHARGING, beSnowflakeProxy)
    }

    // https://github.com/guardianproject/orbot-android/issues/1798
    // this *should* be true, we want snowflake to be Wi-Fi only
    fun limitSnowflakeProxyingWifi(): Boolean {
        return cr?.getPrefBoolean(PREF_BE_A_SNOWFLAKE_LIMIT_WIFI, true) ?: true
    }

    fun limitSnowflakeProxyingCharging(): Boolean {
        return cr?.getPrefBoolean(PREF_BE_A_SNOWFLAKE_LIMIT_CHARGING) ?: false
    }

    @JvmStatic
    fun useDebugLogging(): Boolean {
        return cr?.getPrefBoolean(PREF_ENABLE_LOGGING) ?: false
    }

    fun openProxyOnAllInterfaces(context: Context): Boolean {
        val prefSet = cr?.getPrefBoolean(PREF_OPEN_PROXY_ON_ALL_INTERFACES) ?: false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN) {
            // on API 37+ this also needs the ACCESS_LOCAL_NETWORK permission
            return prefSet && NetworkUtils.needsAccessLocalNetworkPermission(context) != true
        }
        return prefSet
    }

    @RequiresApi(Build.VERSION_CODES.CINNAMON_BUN)
    fun resetOpenProxyOnAllInterfacesIfPermissionRevoked(context: Context) {
        // if the preference was set
        if (cr?.getPrefBoolean(PREF_OPEN_PROXY_ON_ALL_INTERFACES) ?: false) {
            // but the permission was revoked by the user outside Orbot
            if (NetworkUtils.needsAccessLocalNetworkPermission(context) == true) {
                cr?.putPref(PREF_OPEN_PROXY_ON_ALL_INTERFACES, false)
            }
        }
    }

    @JvmStatic
    fun useVpn(): Boolean {
        return cr?.getPrefBoolean(PREF_USE_VPN) ?: false
    }

    @JvmStatic
    fun putUseVpn(value: Boolean) {
        cr?.putPref(PREF_USE_VPN, value)
    }

    var snowflakeNeedsQualityCheck: Boolean
        get() {
            val last = cr?.getPrefLong(PREF_LAST_SNOWFLAKE_QUALITY_CHECK) ?: 0

            // A new quality check should be done every 24 hours.
            return last <= System.currentTimeMillis() - 24 * 60 * 60 * 1000
        }
        set(value) {
            cr?.putPref(
                PREF_LAST_SNOWFLAKE_QUALITY_CHECK,
                if (value) 0 else System.currentTimeMillis()
            )
        }

    fun startOnBoot(): Boolean {
        return cr?.getPrefBoolean(PREF_START_ON_BOOT, true) ?: true
    }

    @JvmStatic
    var exitNodes: String?
        get() = cr?.getPrefString(PREF_EXIT_NODES)
        set(country) = cr?.putPref(PREF_EXIT_NODES, country) ?: Unit

    var lastSnowflakeNatType: String
        get() = cr?.getPrefString(PREF_LAST_SNOWFLAKE_NAT_TYPE) ?: IPtProxy.IPtProxy.NATUnknown
        set(natType) = cr?.putPref(PREF_LAST_SNOWFLAKE_NAT_TYPE, natType) ?: Unit

    var snowflakeProxyRunning: Boolean
        get() = cr?.getPrefBoolean(PREF_LAST_SNOWFLAKE_ACTIVE) ?: false
        set(isRunning) = cr?.putPref(PREF_LAST_SNOWFLAKE_ACTIVE, isRunning) ?: Unit

    // see https://github.com/guardianproject/orbot-android/issues/1795
    var snowflakeUpnpPorts: String
        get() = cr?.getPrefString(PREF_SNOWFLAKE_UPNP_PORTS) ?: ""
        set(value) = cr?.putPref(PREF_SNOWFLAKE_UPNP_PORTS, value) ?: Unit

    val snowflakesServed: Int
        get() = cr?.getPrefInt(PREF_SNOWFLAKES_SERVED_COUNT) ?: 0

    val snowflakesServedWeekly: Int
        get() {
            refreshWeeklyServedIfNeeded()
            return cr?.getPrefInt(PREF_SNOWFLAKES_SERVED_COUNT_WEEKLY) ?: 0
        }

    fun addSnowflakeServed() {
        refreshWeeklyServedIfNeeded()
        cr?.putPref(PREF_SNOWFLAKES_SERVED_COUNT, snowflakesServed + 1)
        cr?.putPref(PREF_SNOWFLAKES_SERVED_COUNT_WEEKLY, snowflakesServedWeekly + 1)
    }

    fun refreshWeeklyServedIfNeeded(clearAllWeeklyOverride: Boolean = false) {
        val week = System.currentTimeMillis().milliseconds.inWholeDays.div(7).toInt()
        if (clearAllWeeklyOverride || (cr?.getPrefInt(PREF_SNOWFLAKES_SERVED_WEEK_TIMESTAMP)
                ?: 0) != week
        ) {
            cr?.putPref(PREF_SNOWFLAKES_SERVED_COUNT_WEEKLY, 0)
            cr?.putPref(PREF_SNOWFLAKES_SERVED_WEEK_TIMESTAMP, week)
        }
    }

    @JvmStatic
    var transport: Transport
        /**
         * @return How Orbot is configured to attempt to connect to Tor
         */
        get() = Transport.fromId(cr?.getPrefString(PREF_CONNECTION_PATHWAY) ?: Transport.NONE.id)
        /**
         * Set how Orbot should initialize a tor connection (direct, with a PT, etc)
         */
        set(value) = cr?.putPref(PREF_CONNECTION_PATHWAY, value.id) ?: Unit

    var smartConnect: Boolean
        get() = cr?.getPrefBoolean(PREF_USE_SMART_CONNECT) ?: false
        set(value) = cr?.putPref(PREF_USE_SMART_CONNECT, value) ?: Unit


    var smartConnectTimeout: Int
        get() = cr?.getPrefInt(PREF_SMART_CONNECT_TIMEOUT) ?: 30
        set(value) = cr?.putPref(PREF_SMART_CONNECT_TIMEOUT, value) ?: Unit

    // URI, if config present + valid, malformed URL string if config present + invalid
    val outboundProxy: Pair<URI?, String?>
        get() {
            val scheme = cr?.getPrefString(PREF_PROXY_TYPE)?.lowercase()?.trim()
            if (scheme.isNullOrEmpty()) return Pair(null, null)

            if (scheme == ShadowSocks.SCHEME) {
                val config = cr?.getPrefString(PREF_SHADOW_SOCKS_PROXY)?.trim()
                if (config.isNullOrEmpty()) return Pair(null, null)

                return try {
                    Pair(URI(config), null)
                } catch (_: URISyntaxException) {
                    Pair(null, config)
                }
            }

            val host = cr?.getPrefString(PREF_PROXY_HOST)?.trim()
            if (host.isNullOrEmpty()) return Pair(null, null)

            val url = StringBuilder(scheme)
            url.append("://")

            var needsAt = false
            val username = cr?.getPrefString(PREF_PROXY_USERNAME)
            if (!username.isNullOrEmpty()) {
                url.append(username)
                needsAt = true
            }

            val password = cr?.getPrefString(PREF_PROXY_PASSWORD)
            if (!password.isNullOrEmpty()) {
                url.append(":")
                url.append(password)
                needsAt = true
            }

            if (needsAt) url.append("@")

            url.append(host)

            val port = try {
                cr?.getPrefString(PREF_PROXY_PORT)?.trim()?.toInt() ?: 0
            } catch (_: Throwable) {
                0
            }

            if (port in 1..<65536) {
                url.append(":")
                url.append(port)
            }

            url.append("/")

            return try {
                Pair(URI(url.toString()), null)
            } catch (_: URISyntaxException) {
                // can happen when you say put a space in the hostname
                // https://github.com/guardianproject/orbot-android/issues/1563
                // https://www.rfc-editor.org/rfc/inline-errata/rfc3986.html
                Pair(
                    null,
                    url.toString()
                )
            }
        }

    val isPowerUserMode: Boolean
        get() = cr?.getPrefBoolean(PREF_POWER_USER_MODE) ?: false

    var isSecureWindow: Boolean
        get() = cr?.getPrefBoolean(PREF_SECURE_WINDOW_FLAG) ?: false
        set(isFlagSecure) = cr?.putPref(PREF_SECURE_WINDOW_FLAG, isFlagSecure) ?: Unit

    const val DEFAULT_CAMO_DISABLED_ACTIVITY: String = "org.torproject.android.OrbotActivity"

    /**
     * Returns true if a non-Orbot icon is in use (ie Birdie, Paint, etc)
     * When true, conceal information about Tor in notifications
     *
     * Returns false if icon is changed to an alt Orbot icon
     */
    @JvmStatic
    val isCamoEnabled: Boolean
        get() {
            val app = cr?.getPrefString(PREF_CAMO_APP_PACKAGE, DEFAULT_CAMO_DISABLED_ACTIVITY) ?: ""
            if (camoAppAltIconIndex != -1) return false
            return app != DEFAULT_CAMO_DISABLED_ACTIVITY
        }

    val selectedCamoApp: String
        get() = cr?.getPrefString(PREF_CAMO_APP_PACKAGE, DEFAULT_CAMO_DISABLED_ACTIVITY) ?: ""

    fun setCamoAppPackage(packageName: String?) {
        cr?.putPref(PREF_CAMO_APP_PACKAGE, packageName)
    }

    var camoAppDisplayName: String?
        get() = cr?.getPrefString(PREF_CAMO_APP_DISPLAY_NAME) ?: "Android"
        set(name) = cr?.putPref(PREF_CAMO_APP_DISPLAY_NAME, name) ?: Unit

    var camoAppAltIconIndex: Int?
        get() = cr?.getPrefInt(PREF_CAMO_APP_ALT_ICON_INDEX, -1)
        set(index) = cr?.putPref(PREF_CAMO_APP_ALT_ICON_INDEX, index ?: -1) ?: Unit


    val requireDeviceAuthentication: Boolean
        get() = cr?.getPrefBoolean(PREF_REQUIRE_PASSWORD) ?: false

    val disallowBiometricAuthentication: Boolean
        get() = cr?.getPrefBoolean(PREF_DISALLOW_BIOMETRIC_AUTH) ?: false

    val proxySocksPort: String?
        get() = cr?.getPrefString(PREF_SOCKS)

    val proxyHttpPort: String?
        get() = cr?.getPrefString(PREF_HTTP)

    val connectionPadding: Boolean
        get() = cr?.getPrefBoolean(PREF_CONNECTION_PADDING) ?: false

    val reducedConnectionPadding: Boolean
        get() = cr?.getPrefBoolean(PREF_REDUCED_CONNECTION_PADDING, true) ?: true

    val circuitPadding: Boolean
        get() = cr?.getPrefBoolean(PREF_CIRCUIT_PADDING, true) ?: true

    val reducedCircuitPadding: Boolean
        get() = cr?.getPrefBoolean(PREF_REDUCED_CIRCUIT_PADDING, true) ?: true

    val torTransPort: String?
        get() = cr?.getPrefString(PREF_TRANSPORT)

    val torDnsPort: String?
        get() = cr?.getPrefString(PREF_DNSPORT)

    val entryNodes: String?
        get() = cr?.getPrefString("pref_entrance_nodes")

    val excludeNodes: String?
        get() = cr?.getPrefString("pref_exclude_nodes")

    val strictNodes: Boolean
        get() = cr?.getPrefBoolean("pref_strict_nodes") ?: false

    val reachableAddresses: Boolean
        get() = cr?.getPrefBoolean(PREF_REACHABLE_ADDRESSES) ?: false

    val reachableAddressesPorts: String?
        get() = cr?.getPrefString(PREF_REACHABLE_ADDRESSES_PORTS)

    val customTorRc: String?
        get() = cr?.getPrefString(PREF_CUSTOM_TORRC)

    val isolateDest: Boolean
        get() = cr?.getPrefBoolean(PREF_ISOLATE_DEST) ?: false

    val isolatePort: Boolean
        get() = cr?.getPrefBoolean(PREF_ISOLATE_PORT) ?: false

    val isolateProtocol: Boolean
        get() = cr?.getPrefBoolean(PREF_ISOLATE_PROTOCOL) ?: false

    val isolateKeepAlive: Boolean
        get() = cr?.getPrefBoolean(PREF_ISOLATE_KEEP_ALIVE) ?: false

    val preferIpv6: Boolean
        get() = cr?.getPrefBoolean(PREF_PREFER_IPV6, true) ?: true

    val disableIpv4: Boolean
        get() = cr?.getPrefBoolean(PREF_DISABLE_IPV4) ?: false

    var torifiedApps: String
        get() = cr?.getPrefString(OrbotConstants.PREFS_KEY_TORIFIED) ?: ""
        set(value) = cr?.putPref(OrbotConstants.PREFS_KEY_TORIFIED, value) ?: Unit

    var stopShowingPowerUserBatteryOptDialog: Boolean
        get() = cr?.getPrefBoolean(PREF_POWER_BATTERY_DIALOG_HIDE) ?: false
        set(value) = cr?.putPref(PREF_POWER_BATTERY_DIALOG_HIDE, value) ?: Unit


    @JvmStatic
    var torDnsPortResolved: Int
        get() = cr?.getPrefInt(OrbotConstants.PREFS_DNS_PORT) ?: 0
        set(value) = cr?.putPref(OrbotConstants.PREFS_DNS_PORT, value) ?: Unit

    @JvmStatic
    fun orbotServiceLogClear() {
        cr?.putPref(PREF_ORBOT_SERVICE_LOG, "")
    }

    @JvmStatic
    fun orbotServiceLogAppend(logLine: String) {
        // Cap the log: appending used to rewrite the whole (encrypted)
        // preference on every line, growing without bound and slowing the
        // service the longer it ran. Keep only the most recent lines.
        val lines = (getOrbotServiceLog() + "\n" + logLine).lines()
        val trimmed = if (lines.size > 300) lines.takeLast(300) else lines
        cr?.putPref(PREF_ORBOT_SERVICE_LOG, trimmed.joinToString("\n"))
    }

    fun getOrbotServiceLog(): String {
        return cr?.getPrefString(PREF_ORBOT_SERVICE_LOG) ?: ""
    }
}
