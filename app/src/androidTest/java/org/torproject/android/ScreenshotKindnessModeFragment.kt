package org.torproject.android

import androidx.navigation.fragment.NavHostFragment
import androidx.test.ext.junit.rules.ActivityScenarioRule
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.torproject.android.util.Prefs
import org.torproject.android.util.putPref
import tools.fastlane.screengrab.Screengrab

class ScreenshotKindnessModeFragment : BaseScreenshotTest() {
    @get:Rule
    var mActivityScenarioRule = ActivityScenarioRule(OrbotActivity::class.java)

    @Before
    fun setupPrefs() {

        repeat(5) { Prefs.addSnowflakeServed() }
        Prefs.refreshWeeklyServedIfNeeded(clearAllWeeklyOverride = true)
        repeat(5) { Prefs.addSnowflakeServed() }
        Prefs.bridgeCountry = ""
        Prefs.snowflakeNeedsQualityCheck = false
        Prefs.beSnowflakeProxy = true
        Prefs.snowflakeProxyRunning = true
        Prefs.lastSnowflakeNatType = IPtProxy.IPtProxy.NATUnrestricted
    }

    @Test
    fun openKindnessModeFragment() {
        // NeblixVPN: Kindness ya no es pestaña de la barra inferior; el destino
        // sigue en el grafo, así que se navega directo con el NavController.
        mActivityScenarioRule.scenario.onActivity { activity ->
            val navHost = activity.supportFragmentManager
                .findFragmentById(R.id.nav_fragment) as NavHostFragment
            navHost.navController.navigate(R.id.kindnessFragment)
        }
        Thread.sleep(300)
        Screengrab.screenshot("D-kindness_mode_screen")
    }

    @After
    fun cleanup() {
        getContext()?.contentResolver?.apply {
            putPref("pref_snowflakes_served", 0)
            putPref("pref_snowflakes_served_weekly", 0)
        }
    }

}