package org.torproject.android

import android.view.View
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.rule.GrantPermissionRule
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * NeblixVPN startup smoke test: the main activity must reach the
 * connection screen (connect button visible) instead of staying on the
 * splash or closing. Runs in CI on an emulator; logcat is dumped by
 * scripts/ci-smoke.sh either way.
 *
 * Deliberately no Espresso onView(): with the Compose runtime on the
 * classpath Espresso looks for compose hierarchies first and fails with
 * "No compose hierarchies found" on this views-only UI. Direct view
 * lookup with polling checks the same thing without that detour.
 */
@LargeTest
@RunWith(AndroidJUnit4::class)
class StartupSmokeTest {

    @get:Rule
    var grantPermissionRule: GrantPermissionRule =
        GrantPermissionRule.grant("android.permission.POST_NOTIFICATIONS")

    @Test
    fun mainActivityReachesConnectionScreen() {
        ActivityScenario.launch(OrbotActivity::class.java).use { scenario ->
            val deadline = System.currentTimeMillis() + 30_000
            var connectVisible = false
            var bottomNavVisible = false
            while (System.currentTimeMillis() < deadline &&
                !(connectVisible && bottomNavVisible)
            ) {
                scenario.onActivity { activity ->
                    connectVisible = activity
                        .findViewById<View>(R.id.btnConnect)
                        ?.let { it.isShown && it.width > 0 && it.height > 0 } == true
                    bottomNavVisible = activity
                        .findViewById<View>(R.id.bottom_navigation)
                        ?.let { it.isShown && it.width > 0 && it.height > 0 } == true
                }
                if (!(connectVisible && bottomNavVisible)) Thread.sleep(500)
            }
            if (!connectVisible) fail("btnConnect not visible after 30s (stuck on splash or closed?)")
            assertTrue("bottom_navigation not visible after 30s", bottomNavVisible)
        }
    }
}
