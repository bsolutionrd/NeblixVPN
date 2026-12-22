package org.torproject.android

import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.ext.junit.rules.ActivityScenarioRule
import org.hamcrest.Matchers.allOf
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.torproject.android.util.Prefs
import tools.fastlane.screengrab.Screengrab

class ScreenshotChooseApps : BaseScreenshotTest() {

    @Before
    fun setupVpnAppsInSharedPrefs() {
        // "select" for the user Signal and Google Chrome
        Prefs.setContext(getContext())
        Prefs.isSecureWindow = false
        Prefs.torifiedApps = "org.thoughtcrime.securesms|com.android.chrome"
    }

    @get:Rule
    var mActivityScenarioRule = ActivityScenarioRule(OrbotActivity::class.java)

    @Test
    fun screenshotChooseApps() {
        // NeblixVPN: elegir apps es la pestaña Apps de la barra inferior.
        onView(allOf(withId(R.id.appManager), isDisplayed())).perform(click())
        Thread.sleep(1650) // wait for apps to load on the "Apps" screen
        Screengrab.screenshot("C-Choose_Apps")
    }
}
