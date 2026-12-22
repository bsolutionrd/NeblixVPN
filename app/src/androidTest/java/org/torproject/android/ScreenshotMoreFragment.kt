package org.torproject.android

import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.scrollTo
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.ext.junit.rules.ActivityScenarioRule
import org.hamcrest.Matchers.allOf
import org.junit.Rule
import org.junit.Test
import tools.fastlane.screengrab.Screengrab

class ScreenshotMoreFragment : BaseScreenshotTest() {
    @get:Rule
    var mActivityScenarioRule = ActivityScenarioRule(OrbotActivity::class.java)

    @Test
    fun openMoreFragment() {
        // NeblixVPN: «Más funciones» vive dentro de la pestaña Ajustes.
        onView(allOf(withId(R.id.neblixSettingsFragment), isDisplayed())).perform(click())
        onView(withId(R.id.btnMoreFunctions)).perform(scrollTo(), click())
        Screengrab.screenshot("E-more_screen")
    }
}
