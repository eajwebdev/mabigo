package ph.mabinay.mabigo.core.designsystem

import android.app.Application
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import ph.mabinay.mabigo.core.designsystem.brand.BrandedSplash
import ph.mabinay.mabigo.core.designsystem.eaj.Eaj
import ph.mabinay.mabigo.core.designsystem.eaj.EajAboutCard
import ph.mabinay.mabigo.core.designsystem.eaj.PoweredByEAJ
import ph.mabinay.mabigo.core.designsystem.theme.MabiGoTheme

/** EAJ credit (brief section 7). Robolectric 4.18 has no API 23 runtime, so this runs on API 35. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class EajCreditTest {

    @get:Rule
    val compose = createComposeRule()

    private fun assertFacebookOpened() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val intent = shadowOf(app).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals(Eaj.FACEBOOK_URL, intent.dataString)
        assertEquals("https://www.facebook.com/eajwebdev", intent.dataString)
    }

    @Test
    fun footer_tap_opens_eaj_facebook_page() {
        compose.setContent { MabiGoTheme { PoweredByEAJ() } }
        compose.onNodeWithText("Powered by EAJ Web Development Services").assertIsDisplayed().performClick()
        assertFacebookOpened()
    }

    @Test
    fun light_footer_tap_opens_eaj_facebook_page() {
        compose.setContent { MabiGoTheme { PoweredByEAJ(onDark = false) } }
        compose.onNodeWithText("Powered by EAJ Web Development Services").performClick()
        assertFacebookOpened()
    }

    @Test
    fun splash_shows_mabigo_logo_and_eaj_credit() {
        compose.setContent { MabiGoTheme { BrandedSplash() } }
        compose.onNodeWithContentDescription("MabiGo").assertIsDisplayed()
        compose.onNodeWithText("Developed by", substring = true).assertIsDisplayed()
        compose.onNodeWithText("EAJ Web Development Services", substring = true).assertIsDisplayed().performClick()
        assertFacebookOpened()
    }

    @Test
    fun about_card_button_opens_eaj_facebook_page() {
        compose.setContent { MabiGoTheme { EajAboutCard() } }
        compose.onNodeWithText("Edwin Abril Jr., Lead Developer").assertIsDisplayed()
        compose.onNodeWithText("Visit us on Facebook").performClick()
        assertFacebookOpened()
    }
}
