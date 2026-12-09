package ph.mabinay.mabigo.core.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ph.mabinay.mabigo.core.designsystem.brand.MabiGoLogoStacked
import ph.mabinay.mabigo.core.designsystem.component.MabiButton
import ph.mabinay.mabigo.core.designsystem.theme.MabiColors
import ph.mabinay.mabigo.core.designsystem.theme.MabiGoTheme
import ph.mabinay.mabigo.core.model.AppUpdateInfo
import ph.mabinay.mabigo.core.model.AppUpdateStatus

/**
 * Wraps the whole app. [AppUpdateStatus.Required] covers every screen until the app is
 * updated (Back closes the app); [AppUpdateStatus.Available] asks once and can be skipped.
 *
 * "Download update" opens the link in the phone's browser: the browser downloads the APK and
 * already has the "install unknown apps" permission from the first install, so this is the
 * most reliable path on Android 6 to 15. The new APK installs over the old one (same signing
 * key), keeping the user's data.
 */
@Composable
fun AppUpdateHost(
    status: AppUpdateStatus,
    onDismissAvailable: (AppUpdateInfo) -> Unit,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    Box(Modifier.fillMaxSize()) {
        content()
        when (status) {
            is AppUpdateStatus.Required -> {
                BackHandler { (context as? Activity)?.finish() }
                UpdateRequiredScreen(status, onDownload = { openUrl(context, status.downloadUrl) })
            }
            is AppUpdateStatus.Available -> AlertDialog(
                onDismissRequest = { onDismissAvailable(status.info) },
                title = { Text(stringResource(R.string.update_available_title)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.update_available_body, status.info.latestVersionName))
                        status.info.notes?.let { Text(stringResource(R.string.update_whats_new, it), style = MaterialTheme.typography.bodySmall) }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { openUrl(context, status.info.downloadUrl); onDismissAvailable(status.info) }) {
                        Text(stringResource(R.string.update_download))
                    }
                },
                dismissButton = { TextButton(onClick = { onDismissAvailable(status.info) }) { Text(stringResource(R.string.update_later)) } },
            )
            AppUpdateStatus.UpToDate -> Unit
        }
    }
}

@Composable
fun UpdateRequiredScreen(status: AppUpdateStatus.Required, onDownload: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(MabiColors.Background).statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
    ) {
        MabiGoLogoStacked(Modifier.width(150.dp))
        Text(stringResource(R.string.update_required_title), style = MaterialTheme.typography.headlineSmall, color = MabiColors.Navy, textAlign = TextAlign.Center)
        Text(
            status.versionName?.let { stringResource(R.string.update_required_body_version, it) } ?: stringResource(R.string.update_required_body),
            style = MaterialTheme.typography.bodyLarge, color = MabiColors.Slate, textAlign = TextAlign.Center,
        )
        status.notes?.let {
            Text(
                stringResource(R.string.update_whats_new, it), style = MaterialTheme.typography.bodyMedium, color = MabiColors.Navy,
                modifier = Modifier.fillMaxWidth().background(MabiColors.White, RoundedCornerShape(14.dp)).padding(14.dp),
            )
        }
        MabiButton(stringResource(R.string.update_download), onClick = onDownload, enabled = status.downloadUrl.isNotBlank(), modifier = Modifier.fillMaxWidth())
        Text(
            stringResource(R.string.update_steps), style = MaterialTheme.typography.bodySmall, color = MabiColors.Slate,
            modifier = Modifier.fillMaxWidth().background(MabiColors.AmberTint, RoundedCornerShape(14.dp)).padding(14.dp),
        )
    }
}

@Preview(widthDp = 360, heightDp = 720)
@Composable
private fun UpdateRequiredPreview() {
    MabiGoTheme { UpdateRequiredScreen(AppUpdateStatus.Required("1.0.2", "https://mabigo.example/download/passenger", "Faster map"), {}) }
}
