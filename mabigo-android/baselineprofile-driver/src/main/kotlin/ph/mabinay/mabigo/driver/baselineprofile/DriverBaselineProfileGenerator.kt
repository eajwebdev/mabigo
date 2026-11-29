package ph.mabinay.mabigo.driver.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Generates the startup Baseline Profile for the driver app (cold start on 1-2 GB phones).
 *
 * Run on a real phone (API 28+, USB debugging):  ./gradlew :app-driver:generateBaselineProfile
 * The result goes to app-driver/src/release/generated/baselineProfiles/ and replaces nothing in
 * the hand-written app-driver/src/main/baseline-prof.txt (both are merged into the release build).
 * A fresh install opens on the login screen, which is what most cold starts show after a logout.
 */
@RunWith(AndroidJUnit4::class)
@LargeTest
class DriverBaselineProfileGenerator {

    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() = rule.collect(
        packageName = "ph.mabinay.mabigo.driver",
        includeInStartupProfile = true,
    ) {
        pressHome()
        startActivityAndWait()
        // Splash -> login (logged out) or Home (logged in).
        device.wait(Until.hasObject(By.pkg("ph.mabinay.mabigo.driver").depth(0)), 5_000)
        device.waitForIdle(3_000)
    }
}
