package ph.mabinay.mabigo.core.designsystem.brand

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ph.mabinay.mabigo.core.designsystem.R
import ph.mabinay.mabigo.core.designsystem.component.LightStatusBarIcons
import ph.mabinay.mabigo.core.designsystem.eaj.openEajFacebook
import ph.mabinay.mabigo.core.designsystem.theme.MabiColors
import ph.mabinay.mabigo.core.designsystem.theme.MabiGoTheme

/** The MabiGo pin mark. [variant] picks the colour version from the logo kit. */
enum class MarkVariant(val drawable: Int) {
    Color(R.drawable.mabigo_mark_color),
    Navy(R.drawable.mabigo_mark_navy),
    Pink(R.drawable.mabigo_mark_pink),
    White(R.drawable.mabigo_mark_white),
}

@Composable
fun MabiGoMark(modifier: Modifier = Modifier, size: Dp = 48.dp, variant: MarkVariant = MarkVariant.Color) {
    Image(
        painter = painterResource(variant.drawable),
        contentDescription = stringResource(R.string.mabigo_logo_description),
        modifier = modifier.size(size),
    )
}

/** Stacked logo (pin above "MabiGo" + tagline). [onDark] uses the navy version for splash screens. */
@Composable
fun MabiGoLogoStacked(modifier: Modifier = Modifier, onDark: Boolean = false) {
    Image(
        painter = painterResource(if (onDark) R.drawable.mabigo_logo_stacked_dark else R.drawable.mabigo_logo_stacked),
        contentDescription = stringResource(R.string.mabigo_logo_description),
        modifier = modifier,
    )
}

/** Horizontal logo for headers. [onDark] = white text version, [withTagline] = false for tight spaces. */
@Composable
fun MabiGoLogoHorizontal(modifier: Modifier = Modifier, onDark: Boolean = false, withTagline: Boolean = true) {
    val res = when {
        onDark -> R.drawable.mabigo_logo_horizontal_white
        withTagline -> R.drawable.mabigo_logo_horizontal
        else -> R.drawable.mabigo_logo_horizontal_notag
    }
    Image(
        painter = painterResource(res),
        contentDescription = stringResource(R.string.mabigo_logo_description),
        modifier = modifier,
    )
}

/**
 * Branded splash shown for ~1.2 s after the system splash (brief section 7):
 * MabiGo stacked logo + "Developed by EAJ Web Development Services" + EAJ mark.
 * The EAJ credit is tappable and opens the Facebook page. Timing is owned by the caller.
 */
@Composable
fun BrandedSplash(
    modifier: Modifier = Modifier,
    subtitle: String? = null,
) {
    val context = LocalContext.current
    LightStatusBarIcons()
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MabiColors.Navy),
    ) {
        Column(
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            MabiGoLogoStacked(onDark = true, modifier = Modifier.widthIn(max = 280.dp).fillMaxWidth())
            if (subtitle != null) {
                Spacer(Modifier.height(8.dp))
                Text(subtitle, style = MaterialTheme.typography.titleMedium, color = MabiColors.BrightPink, textAlign = TextAlign.Center)
            }
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 28.dp)
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button, onClickLabel = stringResource(R.string.eaj_open_facebook_label)) {
                    openEajFacebook(context)
                }
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.eaj_developed_by), style = MaterialTheme.typography.labelMedium, color = MabiColors.Muted)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                Image(
                    painter = painterResource(R.drawable.eaj_mark_on_dark),
                    contentDescription = stringResource(R.string.eaj_logo_description),
                    modifier = Modifier.height(28.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.eaj_name), style = MaterialTheme.typography.titleSmall, color = MabiColors.White)
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 720)
@Composable
private fun BrandedSplashPreview() {
    MabiGoTheme { BrandedSplash(subtitle = "Driver") }
}

@Preview(showBackground = true)
@Composable
private fun LogosPreview() {
    MabiGoTheme {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MarkVariant.entries.forEach { v ->
                    Box(Modifier.background(MabiColors.Navy).padding(4.dp)) { MabiGoMark(variant = v, size = 40.dp) }
                }
            }
            MabiGoLogoHorizontal(Modifier.width(220.dp))
            MabiGoLogoStacked(Modifier.width(200.dp))
        }
    }
}
