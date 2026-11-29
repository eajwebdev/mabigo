package ph.mabinay.mabigo.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ph.mabinay.mabigo.core.designsystem.brand.BrandedSplash
import ph.mabinay.mabigo.core.designsystem.brand.MabiGoLogoHorizontal
import ph.mabinay.mabigo.core.designsystem.brand.MabiGoMark
import ph.mabinay.mabigo.core.designsystem.brand.MarkVariant
import ph.mabinay.mabigo.core.designsystem.component.GpsOffBanner
import ph.mabinay.mabigo.core.designsystem.component.MabiButton
import ph.mabinay.mabigo.core.designsystem.component.MabiButtonStyle
import ph.mabinay.mabigo.core.designsystem.component.MabiTextField
import ph.mabinay.mabigo.core.designsystem.component.NoInternetBanner
import ph.mabinay.mabigo.core.designsystem.component.StatusChip
import ph.mabinay.mabigo.core.designsystem.component.StatusTone
import ph.mabinay.mabigo.core.designsystem.component.VerifiedBadge
import ph.mabinay.mabigo.core.designsystem.eaj.EajAboutCard
import ph.mabinay.mabigo.core.designsystem.eaj.PoweredByEAJ
import ph.mabinay.mabigo.core.designsystem.theme.MabiColors
import ph.mabinay.mabigo.core.designsystem.theme.MabiGoTheme

/** Renders design-system screens to PNG (build/outputs/roborazzi) for visual review. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h740dp-xhdpi")
class DesignSystemScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun branded_splash() {
        compose.setContent { MabiGoTheme { BrandedSplash() } }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/branded_splash.png")
    }

    @Test
    fun components() {
        compose.setContent {
            MabiGoTheme {
                Column(
                    Modifier.background(MabiColors.Background).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MabiGoLogoHorizontal(Modifier.width(200.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MarkVariant.entries.forEach { v ->
                            Column(Modifier.background(MabiColors.Navy).padding(4.dp)) { MabiGoMark(variant = v, size = 36.dp) }
                        }
                    }
                    MabiButton("Book MabiGo", onClick = {}, modifier = Modifier.fillMaxWidth())
                    MabiButton("Cancel", onClick = {}, style = MabiButtonStyle.Ghost, modifier = Modifier.fillMaxWidth())
                    MabiTextField(value = "", onValueChange = {}, label = "Mobile number", placeholder = "09XX XXX XXXX")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusChip("Online", StatusTone.Success)
                        StatusChip("Pending", StatusTone.Warning)
                        VerifiedBadge()
                    }
                    NoInternetBanner(onRetry = {})
                    GpsOffBanner(onTurnOn = {})
                    PoweredByEAJ()
                }
            }
        }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/components.png")
    }

    @Test
    fun eaj_about_card() {
        compose.setContent { MabiGoTheme { Column(Modifier.background(MabiColors.Background).padding(16.dp)) { EajAboutCard() } } }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/eaj_about_card.png")
    }
}
