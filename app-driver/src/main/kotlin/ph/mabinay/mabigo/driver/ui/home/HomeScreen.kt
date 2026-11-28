package ph.mabinay.mabigo.driver.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ph.mabinay.mabigo.driver.R
import ph.mabinay.mabigo.core.designsystem.brand.MabiGoLogoHorizontal
import ph.mabinay.mabigo.core.designsystem.component.MabiButton
import ph.mabinay.mabigo.core.designsystem.component.MabiButtonStyle
import ph.mabinay.mabigo.core.designsystem.component.NoInternetBanner
import ph.mabinay.mabigo.core.designsystem.component.StatusChip
import ph.mabinay.mabigo.core.designsystem.component.StatusTone
import ph.mabinay.mabigo.core.designsystem.eaj.PoweredByEAJ
import ph.mabinay.mabigo.core.designsystem.theme.MabiColors
import ph.mabinay.mabigo.core.designsystem.theme.MabiGoTheme

@Composable
fun HomeRoute(
    onOpenMapPreview: () -> Unit,
    onOpenRealtimeTest: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HomeScreen(
        state = state,
        onRetry = viewModel::checkApi,
        onOpenMapPreview = onOpenMapPreview,
        onOpenRealtimeTest = onOpenRealtimeTest,
    )
}

/** Foundation-phase driver home (replaced by Go Online / approval flow in prompt 08). Always ends with the EAJ footer. */
@Composable
fun HomeScreen(
    state: HomeUiState,
    onRetry: () -> Unit,
    onOpenMapPreview: () -> Unit,
    onOpenRealtimeTest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().background(MabiColors.Background)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MabiColors.Navy)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MabiGoLogoHorizontal(onDark = true, modifier = Modifier.width(150.dp))
            Spacer(Modifier.width(8.dp))
            StatusChip(stringResource(R.string.driver_badge), StatusTone.Brand, showDot = false)
            Spacer(Modifier.weight(1f))
            StatusChip(
                text = stringResource(if (state.isOnline) R.string.status_online else R.string.status_offline),
                tone = if (state.isOnline) StatusTone.Success else StatusTone.Neutral,
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!state.isOnline) NoInternetBanner(onRetry = onRetry)
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(MabiColors.White, RoundedCornerShape(18.dp))
                    .padding(18.dp),
            ) {
                Text(stringResource(R.string.home_greeting), style = MaterialTheme.typography.headlineSmall, color = MabiColors.Navy)
                Spacer(Modifier.height(4.dp))
                Text(stringResource(R.string.home_subtitle), style = MaterialTheme.typography.bodyMedium, color = MabiColors.Slate)
                Spacer(Modifier.height(14.dp))
                val (label, tone) = when (val s = state.apiStatus) {
                    ApiStatus.Checking -> stringResource(R.string.home_api_checking) to StatusTone.Warning
                    ApiStatus.Ok -> stringResource(R.string.home_api_ok) to StatusTone.Success
                    is ApiStatus.Error -> stringResource(R.string.home_api_error, s.code) to StatusTone.Danger
                }
                StatusChip(label, tone)
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.home_build_info, state.versionName, state.apiBaseUrl),
                    style = MaterialTheme.typography.bodySmall,
                    color = MabiColors.Slate,
                )
                Text(
                    stringResource(if (state.pushConfigured) R.string.home_push_ready else R.string.home_push_missing),
                    style = MaterialTheme.typography.bodySmall,
                    color = MabiColors.Slate,
                )
            }
            if (state.showDevTools) {
                Text(stringResource(R.string.home_dev_tools), style = MaterialTheme.typography.titleSmall, color = MabiColors.Slate)
                MabiButton(stringResource(R.string.home_map_preview), onClick = onOpenMapPreview, modifier = Modifier.fillMaxWidth())
                MabiButton(
                    stringResource(R.string.home_realtime_test),
                    onClick = onOpenRealtimeTest,
                    style = MabiButtonStyle.Dark,
                    modifier = Modifier.fillMaxWidth(),
                )
                MabiButton(
                    stringResource(R.string.home_retry_api),
                    onClick = onRetry,
                    style = MabiButtonStyle.Ghost,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        PoweredByEAJ(modifier = Modifier.navigationBarsPadding())
    }
}

@Preview(widthDp = 360, heightDp = 720)
@Composable
private fun HomeScreenPreview() {
    MabiGoTheme {
        HomeScreen(
            state = HomeUiState(versionName = "0.6.0", apiBaseUrl = "http://10.0.2.2:8000/api/v1/", isOnline = false, apiStatus = ApiStatus.Ok),
            onRetry = {}, onOpenMapPreview = {}, onOpenRealtimeTest = {},
        )
    }
}
