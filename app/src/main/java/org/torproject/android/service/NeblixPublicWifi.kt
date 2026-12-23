package org.torproject.android.service

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.VpnService
import android.net.wifi.WifiInfo
import android.os.Build
import android.util.Log
import org.torproject.android.util.Prefs
import org.torproject.android.util.sendIntentToService
import org.torproject.jni.TorService

/**
 * NeblixVPN "connect only on public wifi": when the toggle is on and the
 * phone joins an open (unsecured) wifi network, Tor starts by itself; when
 * the phone leaves it, Tor stops again only if this mode started it. A
 * manual connection is never touched. Android may hide wifi security
 * details without location permission; in that case nothing auto-starts,
 * which the settings text explains.
 */
object NeblixPublicWifi {
    private const val TAG = "NeblixPublicWifi"
    private var registered = false

    fun startWatching(context: Context) {
        if (registered) return
        registered = true
        val app = context.applicationContext
        try {
            val cm = app.getSystemService(ConnectivityManager::class.java) ?: return
            val request = NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR)
                .build()
            cm.registerNetworkCallback(request, object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) = evaluate(app)
                override fun onLost(network: Network) = evaluate(app)
                override fun onCapabilitiesChanged(
                    network: Network, caps: NetworkCapabilities
                ) = evaluate(app)
            })
        } catch (e: Throwable) {
            Log.w(TAG, "network callback failed", e)
        }
        evaluate(app)
    }

    /** Re-check now (e.g. right after the user flips the toggle). */
    fun evaluate(context: Context) {
        val app = context.applicationContext
        try {
            if (!Prefs.publicWifiOnly) return
            val openWifi = isOnOpenWifi(app)
            if (openWifi && !Prefs.torOn) {
                // Only auto-start when the VPN is already prepared; never
                // pop a system dialog from the background.
                if (VpnService.prepare(app) != null) return
                Prefs.publicWifiAutoStarted = true
                Prefs.putUseVpn(true)
                app.sendIntentToService(
                    Intent(app, OrbotService::class.java)
                        .setAction(TorService.ACTION_START)
                        .putExtra(OrbotConstants.EXTRA_NOT_SYSTEM, true)
                )
            } else if (!openWifi && Prefs.torOn && Prefs.publicWifiAutoStarted) {
                Prefs.publicWifiAutoStarted = false
                app.sendIntentToService(TorService.ACTION_STOP)
            }
        } catch (e: Throwable) {
            Log.w(TAG, "evaluate failed", e)
        }
    }

    private fun isOnOpenWifi(context: Context): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
        // Look at every network: when our own VPN is up the active network
        // is the VPN, but the underlying wifi still shows in allNetworks.
        for (network in cm.allNetworks) {
            val caps = cm.getNetworkCapabilities(network) ?: continue
            if (!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) continue
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val wifi = caps.transportInfo as? WifiInfo ?: continue
                if (wifi.currentSecurityType == WifiInfo.SECURITY_TYPE_OPEN) return true
            } else {
                @Suppress("DEPRECATION")
                val wifiManager = context.applicationContext
                    .getSystemService(Context.WIFI_SERVICE) as? android.net.wifi.WifiManager
                @Suppress("DEPRECATION")
                val info = wifiManager?.connectionInfo ?: continue
                @Suppress("DEPRECATION")
                val results = try {
                    wifiManager.scanResults
                } catch (_: Throwable) {
                    null
                }
                val match = results?.firstOrNull { it.BSSID == info.bssid }
                val capsText = match?.capabilities.orEmpty()
                if (match != null && !capsText.contains("WEP") &&
                    !capsText.contains("WPA") && !capsText.contains("SAE") &&
                    !capsText.contains("EAP")
                ) return true
            }
        }
        return false
    }
}
