package ph.mabinay.mabigo.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Generates the startup Baseline Profile for the passenger app (cold start on 1-2 GB phones).
 *
 * Run: ./gradlew :app-passenger:generateBaselineProfile   (needs a connected device / emulator, API 28+)
 * The result is written to app-passenger/src/release/generated/baselineProfiles/ and merged with
 * the hand-written app-passenger/src/main/baseline-prof.txt.
 */
@RunWith(AndroidJUnit4::class)
@LargeTest
class BaselineProfileGenerator {

    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() = rule.collect(
        packageName = "ph.mabinay.mabigo",
        includeInStartupProfile = true,
    ) {
        pressHome()
        startActivityAndWait()
        // Splash (1.2 s) -> home.
        device.waitForIdle(3_000)
    }
}
