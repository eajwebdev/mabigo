package ph.mabinay.mabigo.core.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ph.mabinay.mabigo.core.designsystem.R as DsR
import ph.mabinay.mabigo.core.designsystem.component.LightStatusBarIcons
import ph.mabinay.mabigo.core.designsystem.component.MabiButton
import ph.mabinay.mabigo.core.designsystem.component.MabiButtonStyle
import ph.mabinay.mabigo.core.designsystem.component.NoInternetBanner
import ph.mabinay.mabigo.core.designsystem.theme.MabiColors
import ph.mabinay.mabigo.core.designsystem.theme.MabiGoTheme
import ph.mabinay.mabigo.core.network.ConnectivityNetworkMonitor

/** Navy title bar with a back arrow, used by the secondary screens. */
@Composable
fun ScreenHeader(title: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    LightStatusBarIcons()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(MabiColors.Navy)
            .statusBarsPadding()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(painterResource(DsR.drawable.ic_mabi_arrow_back), stringResource(R.string.action_back), tint = MabiColors.White)
        }
        Text(title, style = MaterialTheme.typography.titleLarge, color = MabiColors.White)
    }
}

/**
 * Phone connectivity for screens whose ViewModel does not track it (prompt 10 state audit):
 * the same callback as NetworkMonitor, collected while the screen is shown.
 */
@Composable
fun rememberIsOnline(): Boolean {
    val context = LocalContext.current.applicationContext
    val flow = remember(context) { ConnectivityNetworkMonitor(context).isOnline }
    val online by flow.collectAsState(initial = true)
    return online
}

/** [OfflineBanner] that watches connectivity itself. */
@Composable
fun AutoOfflineBanner(onRetry: () -> Unit = {}, modifier: Modifier = Modifier) = OfflineBanner(rememberIsOnline(), onRetry, modifier)

/** "No internet" banner shown while offline (every screen). */
@Composable
fun OfflineBanner(isOnline: Boolean, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    if (!isOnline) NoInternetBanner(onRetry = onRetry, modifier = modifier)
}

/**
 * Blocked phone/device (no-shows or admin). The server message already includes the LGU contact.
 */
@Composable
fun BlockedNotice(message: String, hotline: String?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MabiColors.DangerTint, RoundedCornerShape(18.dp))
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(painterResource(DsR.drawable.ic_mabi_error), null, tint = MabiColors.Danger, modifier = Modifier.size(48.dp))
        Text(stringResource(R.string.blocked_title), style = MaterialTheme.typography.titleLarge, color = MabiColors.Navy, textAlign = TextAlign.Center)
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MabiColors.Ink, textAlign = TextAlign.Center)
        if (hotline != null) {
            Spacer(Modifier.height(4.dp))
            MabiButton(
                text = stringResource(R.string.blocked_call_lgu, hotline),
                onClick = { dial(context, hotline) },
                style = MabiButtonStyle.Dark,
                leadingIcon = DsR.drawable.ic_mabi_call,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
fun BlockedDialog(message: String, hotline: String?, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_ok)) } },
        text = { BlockedNotice(message, hotline) },
    )
}

/** Opens the dialer (no CALL_PHONE permission needed). */
fun dial(context: Context, number: String) {
    open(context, Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + number.filter { it.isDigit() || it == '+' })))
}

fun openUrl(context: Context, url: String) = open(context, Intent(Intent.ACTION_VIEW, Uri.parse(url)))

fun shareText(context: Context, subject: String, text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain")
        .putExtra(Intent.EXTRA_SUBJECT, subject)
        .putExtra(Intent.EXTRA_TEXT, text)
    open(context, Intent.createChooser(send, subject))
}

private fun open(context: Context, intent: Intent) {
    try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        // Nothing to open it with (very rare); ignore.
    }
}

@Preview(showBackground = true)
@Composable
private fun BlockedNoticePreview() {
    MabiGoTheme {
        BlockedNotice(
            message = "This phone number is blocked. Please contact the LGU of Mabinay at 0917 000 0000.",
            hotline = "0917 000 0000",
            modifier = Modifier.padding(16.dp),
        )
    }
}
