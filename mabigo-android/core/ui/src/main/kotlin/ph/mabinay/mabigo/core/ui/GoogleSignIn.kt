package ph.mabinay.mabigo.core.ui

import android.content.Context
import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import ph.mabinay.mabigo.core.designsystem.theme.MabiColors
import ph.mabinay.mabigo.core.designsystem.theme.MabiDimens
import ph.mabinay.mabigo.core.designsystem.theme.MabiGoTheme

sealed interface GoogleSignInResult {
    /** ID token for the API (`google_id_token`), which verifies it with Google. */
    data class Token(val idToken: String) : GoogleSignInResult
    data object Cancelled : GoogleSignInResult
    data object Failed : GoogleSignInResult
}

/**
 * Shows Google's account sheet. [activityContext] must be an Activity.
 * [clientId] is the OAuth "Web application" client id from `GET /config` (`google_client_id`);
 * Google also needs an "Android" client with this app's package name and signing SHA-1.
 */
suspend fun requestGoogleIdToken(activityContext: Context, clientId: String): GoogleSignInResult = try {
    val request = GetCredentialRequest(listOf(GetSignInWithGoogleOption.Builder(clientId).build()))
    val credential = CredentialManager.create(activityContext).getCredential(activityContext, request).credential
    if (credential is CustomCredential && credential.type in GOOGLE_TYPES) {
        GoogleSignInResult.Token(GoogleIdTokenCredential.createFrom(credential.data).idToken)
    } else {
        GoogleSignInResult.Failed
    }
} catch (_: GetCredentialCancellationException) {
    GoogleSignInResult.Cancelled
} catch (e: GetCredentialException) {
    Log.w("GoogleSignIn", "${e.type}: ${e.message}")
    GoogleSignInResult.Failed
} catch (_: GoogleIdTokenParsingException) {
    GoogleSignInResult.Failed
}

private val GOOGLE_TYPES = setOf(
    GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL,
    GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_SIWG_CREDENTIAL,
)

/** White "Continue with Google" button with the Google G (Google's branding rules). */
@Composable
fun ContinueWithGoogleButton(onClick: () -> Unit, modifier: Modifier = Modifier, loading: Boolean = false) {
    OutlinedButton(
        onClick = onClick,
        enabled = !loading,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MabiColors.Disabled),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = MabiColors.White, contentColor = MabiColors.Navy, disabledContentColor = MabiColors.Slate),
        modifier = modifier.fillMaxWidth().heightIn(min = MabiDimens.ButtonHeight),
    ) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(20.dp), color = MabiColors.Pink, strokeWidth = 2.dp)
        } else {
            Image(painterResource(R.drawable.ic_google_g), contentDescription = null, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Text(stringResource(R.string.google_continue), style = MaterialTheme.typography.titleSmall)
    }
}

/** "or" between two ways to continue. */
@Composable
fun OrDivider(modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        HorizontalDivider(Modifier.weight(1f), color = MabiColors.Line)
        Text(stringResource(R.string.google_or), style = MaterialTheme.typography.bodySmall, color = MabiColors.Slate)
        HorizontalDivider(Modifier.weight(1f), color = MabiColors.Line)
    }
}

@Preview(showBackground = true)
@Composable
private fun ContinueWithGooglePreview() {
    MabiGoTheme { ContinueWithGoogleButton(onClick = {}) }
}
