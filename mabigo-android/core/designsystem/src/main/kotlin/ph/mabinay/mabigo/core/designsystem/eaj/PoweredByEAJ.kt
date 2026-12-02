package ph.mabinay.mabigo.core.designsystem.eaj

// Copied from the kit's starter/android/PoweredByEAJ.kt. Changes: package/R import for this
// module, visible text moved to strings.xml (brief section 8), Poppins via MaterialTheme.

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ph.mabinay.mabigo.core.designsystem.R

/**
 * EAJ Web Development Services credit, required in every MabiGo app
 * (agreed with the LGU of Mabinay; see the MOA).
 *
 * Tapping the logo or name opens EAJ's official Facebook page.
 *
 * Drawables (copied from assets/eaj/ into res/drawable-nodpi/):
 *   eaj_mark_on_dark.png   <- eaj-mark-on-dark.png   (for navy backgrounds)
 *   eaj_mark_on_light.png  <- eaj-mark-on-light.png  (for white backgrounds)
 *   eaj_logo_full_on_light.png <- eaj-logo-full-on-light.png
 */
object Eaj {
    const val FACEBOOK_URL = "https://www.facebook.com/eajwebdev"
    const val NAME = "EAJ Web Development Services"
    const val LEAD = "Edwin Abril Jr., Lead Developer"
    const val EMAIL = "abriljredwin@gmail.com"

    val Navy = Color(0xFF0A1235)
    val Pink = Color(0xFFD81B60)
    val Muted = Color(0xFFAAB3DC)
}

/** Opens EAJ's Facebook page. Android offers the Facebook app if installed, else the browser. */
fun openEajFacebook(context: Context) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(Eaj.FACEBOOK_URL))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, context.getString(R.string.eaj_visit_fallback, Eaj.FACEBOOK_URL), Toast.LENGTH_LONG).show()
    }
}

/** Opens the phone's mail app addressed to the developer. */
fun emailEaj(context: Context) {
    val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${Eaj.EMAIL}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, Eaj.EMAIL, Toast.LENGTH_LONG).show()
    }
}

/**
 * Footer for the bottom of main screens:
 *   [EAJ mark]  Powered by  EAJ Web Development Services
 */
@Composable
fun PoweredByEAJ(
    modifier: Modifier = Modifier,
    onDark: Boolean = true,
) {
    val context = LocalContext.current
    val bg = if (onDark) Eaj.Navy else Color.White
    val label = if (onDark) Eaj.Muted else Color(0xFF64748B)
    val strong = if (onDark) Color.White else Eaj.Navy
    val poweredBy = stringResource(R.string.eaj_powered_by)
    val short = stringResource(R.string.eaj_short)
    val rest = stringResource(R.string.eaj_rest_of_name)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(bg)
            .heightIn(min = 48.dp) // accessible touch target
            .clickable(
                role = Role.Button,
                onClickLabel = stringResource(R.string.eaj_open_facebook_label),
            ) { openEajFacebook(context) }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = painterResource(
                if (onDark) R.drawable.eaj_mark_on_dark else R.drawable.eaj_mark_on_light,
            ),
            contentDescription = stringResource(R.string.eaj_logo_description),
            modifier = Modifier.height(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = label)) { append("$poweredBy ") }
                withStyle(SpanStyle(color = Eaj.Pink, fontWeight = FontWeight.Bold)) { append("$short ") }
                withStyle(SpanStyle(color = strong, fontWeight = FontWeight.SemiBold)) { append(rest) }
            },
            style = MaterialTheme.typography.bodySmall,
            fontSize = 11.sp,
        )
    }
}

/** Card for the About screen of both apps. */
@Composable
fun EajAboutCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                painter = painterResource(R.drawable.eaj_logo_full_on_light),
                contentDescription = stringResource(R.string.eaj_logo_full_description),
                modifier = Modifier
                    .height(140.dp)
                    .clickable(role = Role.Button) { openEajFacebook(context) },
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.eaj_about_credit),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF334155),
            )
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.eaj_lead), style = MaterialTheme.typography.bodySmall, color = Color(0xFF64748B))
            val emailLabel = stringResource(R.string.eaj_email_label)
            Text(
                text = stringResource(R.string.eaj_email),
                style = MaterialTheme.typography.bodyMedium,
                color = Eaj.Pink,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .heightIn(min = 48.dp) // accessible touch target
                    .clickable(role = Role.Button, onClickLabel = emailLabel) { emailEaj(context) }
                    .padding(horizontal = 8.dp, vertical = 12.dp),
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { openEajFacebook(context) },
                colors = ButtonDefaults.buttonColors(containerColor = Eaj.Navy),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.eaj_visit_facebook), fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PoweredByEAJPreview() {
    Column {
        PoweredByEAJ(onDark = true)
        PoweredByEAJ(onDark = false)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF4F5FA)
@Composable
private fun EajAboutCardPreview() {
    EajAboutCard(Modifier.padding(16.dp))
}
