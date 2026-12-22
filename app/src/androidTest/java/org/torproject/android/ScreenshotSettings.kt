package org.torproject.android

import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.ext.junit.rules.ActivityScenarioRule
import org.hamcrest.Matchers.allOf
import org.junit.Rule
import org.junit.Test
import tools.fastlane.screengrab.Screengrab

class ScreenshotSettings : BaseScreenshotTest() {
    @get:Rule
    var mActivityScenarioRule = ActivityScenarioRule(OrbotActivity::class.java)

    @Test
    fun takeScreenshotOfGeneralSettings() {
        // NeblixVPN: Ajustes es pestaña propia de la barra inferior.
        onView(allOf(withId(R.id.neblixSettingsFragment), isDisplayed())).perform(click())
        Thread.sleep(300)

        Screengrab.screenshot("F-settings_screen")
    }
}
