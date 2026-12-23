package org.torproject.android

import android.app.Application
import android.content.res.Configuration
import android.util.Log
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import org.torproject.android.localization.Languages
import org.torproject.android.localization.LocaleHelper
import org.torproject.android.service.circumvention.Transport.Companion.stateLocation
import androidx.preference.PreferenceManager
import org.torproject.android.util.Prefs

import java.util.Locale

class OrbotApp : Application() {


    override fun onCreate() {
        super.onCreate()
        org.torproject.android.util.StartupErrorLog.install(this)

        // set state dir for IPtProxy
        try {
            stateLocation = cacheDir.path
        } catch (_: Exception) {
            Log.e("OrbotApp", "Couldn't set PT state dir")
        }

        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) {
                super.onStop(owner)
                if (!isAuthenticationPromptOpenLegacyFlag)
                    shouldRequestAuthentication = true
            }

        })

//      useful for finding unclosed sockets...
//        StrictMode.setVmPolicy(
//            VmPolicy.Builder()
//                .detectLeakedClosableObjects()
//                .penaltyLog()
//                .build()
//        )

        Prefs.setContext(applicationContext)
        // NeblixVPN ships with a Spanish UI by default. Main process only:
        // Application.onCreate also runs in the :tor service process, and
        // two processes writing preferences / copying the ad-block list /
        // checking for updates at the same time can race on first launch.
        if (isMainProcess() &&
            !PreferenceManager.getDefaultSharedPreferences(applicationContext)
                .contains(Prefs.PREF_DEFAULT_LOCALE)
        ) {
            Prefs.defaultLocale = "es"
        }
        Prefs.orbotServiceLogClear()
        LocaleHelper.onAttach(applicationContext)

        Languages.setup(OrbotActivity::class.java, R.string.menu_settings)

        setLocale()

        // this code only runs on first install and app updates
        if (Prefs.currentVersionForUpdate < BuildConfig.VERSION_CODE) {
            Prefs.currentVersionForUpdate = BuildConfig.VERSION_CODE
            // don't do anything resource intensive here, instead set a flag to do the task later

            // tell OrbotService it needs to reinstall geoip
            Prefs.isGeoIpReinstallNeeded = true
        }

        // NeblixVPN: update notices and ad-block list preparation, all off
        // the main thread so first launch draws immediately, and only in
        // the main process (see above).
        if (isMainProcess()) {
            try {
                org.torproject.android.service.NeblixPublicWifi
                    .startWatching(applicationContext)
            } catch (_: Throwable) {
            }
            Thread {
                try {
                    org.torproject.android.util.UpdateChecker
                        .schedulePeriodicCheck(applicationContext)
                } catch (_: Throwable) {
                }
                try {
                    org.torproject.android.service.AdBlockListManager
                        .prepareForVpn(applicationContext)
                } catch (_: Throwable) {
                }
                try {
                    org.torproject.android.util.UpdateChecker
                        .checkNow(applicationContext)
                } catch (_: Throwable) {
                }
            }.start()
        }
    }

    private fun isMainProcess(): Boolean {
        val processName = if (android.os.Build.VERSION.SDK_INT >= 28) {
            getProcessName()
        } else {
            val pid = android.os.Process.myPid()
            val manager = getSystemService(android.app.ActivityManager::class.java)
            manager?.runningAppProcesses?.firstOrNull { it.pid == pid }?.processName
        }
        return processName == packageName
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)

        setLocale()
    }

    fun setLocale() {
        val appLocale = Prefs.defaultLocale
        val systemLoc = Locale.getDefault().language
        if (appLocale != systemLoc) {
            Languages.setLanguage(this, appLocale, true)
        }
    }

    companion object {
        var shouldRequestAuthentication: Boolean = true

        // see https://github.com/guardianproject/orbot-android/issues/1340
        var isAuthenticationPromptOpenLegacyFlag: Boolean = false
        fun resetLockFlags() {
            shouldRequestAuthentication = true
            isAuthenticationPromptOpenLegacyFlag = false
        }
    }
}
