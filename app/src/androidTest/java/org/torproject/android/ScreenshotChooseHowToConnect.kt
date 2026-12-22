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

class ScreenshotChooseHowToConnect : BaseScreenshotTest() {

    @get:Rule
    var mActivityScenarioRule = ActivityScenarioRule(OrbotActivity::class.java)

    @Before
    fun setup() {
        Regionalization.countriesWithDnsttSupport
        when (Screengrab.getLocale()) {
            "fa" -> Prefs.bridgeCountry = Regionalization.IRAN
            "tr" -> Prefs.bridgeCountry = Regionalization.TURKEY
            "ru" -> Prefs.bridgeCountry = Regionalization.RUSSIA
            "zh_Hans", "zh_Hant" -> Prefs.bridgeCountry = Regionalization.CHINA
            else -> Prefs.bridgeCountry = ""
        }
    }

    @Test
    fun screenshotChooseHowToConnect() {
        // NeblixVPN: la lista vieja de Orbot (lvConnected) ya no existe;
        // «cómo conectar» es ahora la pestaña Puentes de la barra inferior.
        onView(allOf(withId(R.id.bridgesFragment), isDisplayed())).perform(click())

        isVisible()
        Screengrab.screenshot("B-choose-how")
    }
}
