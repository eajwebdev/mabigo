package ph.mabinay.mabigo.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ph.mabinay.mabigo.core.designsystem.theme.MabiColors

/**
 * Privacy policy + Terms (prompt 10): web pages `/privacy` and `/terms` of mabigo-api.
 * `GET /config` returns `privacy_url` / `terms_url`; when the config has not loaded yet
 * (first start offline) they are built from the API base URL.
 */
object LegalUrls {
    /** `https://host/api/v1/` -> `https://host`. */
    fun webBase(apiBaseUrl: String): String = apiBaseUrl.substringBefore("/api/").trimEnd('/')

    fun privacy(configUrl: String?, apiBaseUrl: String): String = configUrl?.takeIf { it.isNotBlank() } ?: webBase(apiBaseUrl) + "/privacy"

    fun terms(configUrl: String?, apiBaseUrl: String): String = configUrl?.takeIf { it.isNotBlank() } ?: webBase(apiBaseUrl) + "/terms"
}

/** Two links that open the browser (ACTION_VIEW). */
@Composable
fun LegalLinks(privacyUrl: String, termsUrl: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = { openUrl(context, privacyUrl) }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.legal_privacy), color = MabiColors.Pink)
        }
        TextButton(onClick = { openUrl(context, termsUrl) }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.legal_terms), color = MabiColors.Pink)
        }
    }
}
