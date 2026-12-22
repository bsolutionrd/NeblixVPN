package org.torproject.android

import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.rule.GrantPermissionRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * NeblixVPN startup smoke test: the main activity must reach the
 * connection screen (connect button visible) instead of staying on the
 * splash or closing. Runs in CI on an emulator; logcat is dumped by
 * scripts/ci-smoke.sh either way.
 */
@LargeTest
@RunWith(AndroidJUnit4::class)
class StartupSmokeTest {

    @get:Rule
    var grantPermissionRule: GrantPermissionRule =
        GrantPermissionRule.grant("android.permission.POST_NOTIFICATIONS")

    @Test
    fun mainActivityReachesConnectionScreen() {
        ActivityScenario.launch(OrbotActivity::class.java).use {
            onView(withId(R.id.btnConnect)).check(matches(isDisplayed()))
            onView(withId(R.id.bottom_navigation)).check(matches(isDisplayed()))
        }
    }
}
