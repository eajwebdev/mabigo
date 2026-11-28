package ph.mabinay.mabigo.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ph.mabinay.mabigo.core.designsystem.R
import ph.mabinay.mabigo.core.designsystem.theme.MabiColors
import ph.mabinay.mabigo.core.designsystem.theme.MabiGoTheme

/** Centered empty state: icon, title, message and an optional action. */
@Composable
fun EmptyState(
    title: String,
    modifier: Modifier = Modifier,
    message: String? = null,
    @DrawableRes icon: Int = R.drawable.mabigo_mark_navy,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Image(painterResource(icon), contentDescription = null, modifier = Modifier.size(64.dp))
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, color = MabiColors.Navy, textAlign = TextAlign.Center)
        if (message != null) {
            Spacer(Modifier.height(6.dp))
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MabiColors.Slate, textAlign = TextAlign.Center)
        }
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(20.dp))
            MabiButton(actionLabel, onClick = onAction, style = MabiButtonStyle.Dark)
        }
    }
}

/** Full error state with a Retry button. */
@Composable
fun ErrorState(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = stringResource(R.string.error_title),
    message: String? = stringResource(R.string.error_body_generic),
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_mabi_error),
            contentDescription = null,
            tint = MabiColors.Danger,
            modifier = Modifier.size(56.dp),
        )
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, color = MabiColors.Navy, textAlign = TextAlign.Center)
        if (message != null) {
            Spacer(Modifier.height(6.dp))
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MabiColors.Slate, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(20.dp))
        MabiButton(
            text = stringResource(R.string.action_retry),
            onClick = onRetry,
            leadingIcon = R.drawable.ic_mabi_refresh,
        )
    }
}

@Composable
private fun Banner(
    @DrawableRes icon: Int,
    title: String,
    body: String,
    actionLabel: String,
    onAction: () -> Unit,
    container: Color,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(container, RoundedCornerShape(14.dp))
            .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MabiColors.White)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MabiColors.Muted)
        }
        TextButton(onClick = onAction, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(actionLabel, color = accent, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** Shown at the top of screens while offline. */
@Composable
fun NoInternetBanner(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Banner(
        icon = R.drawable.ic_mabi_wifi,
        title = stringResource(R.string.no_internet_title),
        body = stringResource(R.string.no_internet_body),
        actionLabel = stringResource(R.string.action_retry),
        onAction = onRetry,
        container = MabiColors.Navy,
        accent = MabiColors.BrightPink,
        modifier = modifier,
    )
}

/** Shown when location services are off; [onTurnOn] should launch the SettingsClient dialog. */
@Composable
fun GpsOffBanner(onTurnOn: () -> Unit, modifier: Modifier = Modifier) {
    Banner(
        icon = R.drawable.ic_mabi_place,
        title = stringResource(R.string.gps_off_title),
        body = stringResource(R.string.gps_off_body),
        actionLabel = stringResource(R.string.action_turn_on),
        onAction = onTurnOn,
        container = MabiColors.DeepNavy,
        accent = MabiColors.Amber,
        modifier = modifier,
    )
}

/** Dims the screen and blocks touches while [visible]. Place it last in a Box. */
@Composable
fun LoadingOverlay(
    visible: Boolean,
    modifier: Modifier = Modifier,
    message: String? = stringResource(R.string.loading),
) {
    AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut(), modifier = modifier) {
        val interaction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MabiColors.Navy.copy(alpha = 0.55f))
                .clickable(interactionSource = interaction, indication = null, onClick = {}),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .background(MabiColors.White, RoundedCornerShape(18.dp))
                    .padding(horizontal = 28.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator(color = MabiColors.Pink)
                if (message != null) {
                    Spacer(Modifier.height(12.dp))
                    Text(message, style = MaterialTheme.typography.bodyMedium, color = MabiColors.Navy)
                }
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF4F5FA, heightDp = 720)
@Composable
private fun StatesPreview() {
    MabiGoTheme {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            NoInternetBanner(onRetry = {})
            GpsOffBanner(onTurnOn = {})
            EmptyState(title = "No rides yet", message = "Your trips on this phone will show here.")
            ErrorState(onRetry = {})
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 300)
@Composable
private fun LoadingOverlayPreview() {
    MabiGoTheme { Box(Modifier.fillMaxSize()) { LoadingOverlay(visible = true) } }
}
