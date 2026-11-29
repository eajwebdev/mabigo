package ph.mabinay.mabigo.core.designsystem.eaj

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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
// Change this import to your module's R class.
import ph.mabinay.mabigo.core.designsystem.R

/**
 * EAJ Web Development Services credit, required in every MabiGo app
 * (in exchange for the free build for the LGU of Mabinay).
 *
 * Tapping the logo or name opens EAJ's official Facebook page.
 *
 * Needed drawables (copy from assets/eaj/ into res/drawable-nodpi/):
 *   eaj_mark_on_dark.png   <- eaj-mark-on-dark.png   (for navy backgrounds)
 *   eaj_mark_on_light.png  <- eaj-mark-on-light.png  (for white backgrounds)
 *   eaj_logo_full_on_light.png <- eaj-logo-full-on-light.png
 */
object Eaj {
    const val FACEBOOK_URL = "https://www.facebook.com/eajwebdev"
    const val NAME = "EAJ Web Development Services"
    const val LEAD = "Edwin Abril Jr., Lead Developer"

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
        Toast.makeText(context, "Visit ${Eaj.FACEBOOK_URL}", Toast.LENGTH_LONG).show()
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

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(bg)
            .heightIn(min = 48.dp) // accessible touch target
            .clickable(
                role = Role.Button,
                onClickLabel = "Open EAJ Web Development Services on Facebook",
            ) { openEajFacebook(context) }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = painterResource(
                if (onDark) R.drawable.eaj_mark_on_dark else R.drawable.eaj_mark_on_light
            ),
            contentDescription = "EAJ Web Development Services logo",
            modifier = Modifier.height(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = label)) { append("Powered by ") }
                withStyle(SpanStyle(color = Eaj.Pink, fontWeight = FontWeight.Bold)) { append("EAJ ") }
                withStyle(SpanStyle(color = strong, fontWeight = FontWeight.SemiBold)) {
                    append("Web Development Services")
                }
            },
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
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                painter = painterResource(R.drawable.eaj_logo_full_on_light),
                contentDescription = "EAJ Web Development Services logo. Opens Facebook page.",
                modifier = Modifier
                    .height(140.dp)
                    .clickable(role = Role.Button) { openEajFacebook(context) },
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "MabiGo was built and donated to the LGU of Mabinay by ${Eaj.NAME}.",
                textAlign = TextAlign.Center,
                fontSize = 14.sp,
                color = Color(0xFF334155),
            )
            Spacer(Modifier.height(4.dp))
            Text(Eaj.LEAD, fontSize = 12.sp, color = Color(0xFF64748B))
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { openEajFacebook(context) },
                colors = ButtonDefaults.buttonColors(containerColor = Eaj.Navy),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Visit us on Facebook", fontWeight = FontWeight.SemiBold)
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
