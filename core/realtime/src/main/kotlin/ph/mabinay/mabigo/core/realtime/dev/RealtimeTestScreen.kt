package ph.mabinay.mabigo.core.realtime.dev

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ph.mabinay.mabigo.core.designsystem.component.MabiButton
import ph.mabinay.mabigo.core.designsystem.component.MabiButtonStyle
import ph.mabinay.mabigo.core.designsystem.component.StatusChip
import ph.mabinay.mabigo.core.designsystem.component.StatusTone
import ph.mabinay.mabigo.core.designsystem.theme.MabiColors
import ph.mabinay.mabigo.core.designsystem.theme.MabiGoTheme
import ph.mabinay.mabigo.core.realtime.R
import ph.mabinay.mabigo.core.realtime.RealtimeConnectionState

@Composable
fun RealtimeTestRoute(
    onBack: () -> Unit,
    viewModel: RealtimeTestViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    RealtimeTestScreen(
        state = state,
        onBack = onBack,
        onConnect = viewModel::connect,
        onDisconnect = viewModel::disconnect,
        onToggleSubscription = viewModel::toggleSubscription,
        onPingApi = viewModel::pingApi,
    )
}

@Composable
fun RealtimeTestScreen(
    state: RealtimeTestUiState,
    onBack: () -> Unit,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onToggleSubscription: () -> Unit,
    onPingApi: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MabiColors.Background)
            .safeDrawingPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(Modifier.fillMaxWidth()) {
            Text(
                stringResource(R.string.realtime_test_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MabiColors.Navy,
                modifier = Modifier.weight(1f).padding(top = 8.dp),
            )
            TextButton(onClick = onBack) { Text(stringResource(R.string.realtime_back)) }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .background(MabiColors.White, RoundedCornerShape(18.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(stringResource(R.string.realtime_api, state.apiBaseUrl), style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.realtime_endpoint, state.reverbEndpoint), style = MaterialTheme.typography.bodySmall)
            Text(
                stringResource(if (state.appKeyConfigured) R.string.realtime_key_set else R.string.realtime_key_missing),
                style = MaterialTheme.typography.bodySmall,
                color = if (state.appKeyConfigured) MabiColors.SuccessText else MabiColors.Danger,
            )
            Text(stringResource(R.string.realtime_channel, state.channel), style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                StatusChip(state.connection.describe(), state.connection.tone())
                StatusChip(stringResource(R.string.realtime_events_count, state.eventsReceived), StatusTone.Brand, showDot = false)
            }
            Text(
                text = when (val h = state.health) {
                    HealthCheck.NotRun -> stringResource(R.string.realtime_health_not_run)
                    HealthCheck.Running -> stringResource(R.string.realtime_health_running)
                    is HealthCheck.Ok -> stringResource(R.string.realtime_health_ok, h.serverTime ?: "-")
                    is HealthCheck.Failed -> stringResource(R.string.realtime_health_failed, h.code, h.message ?: "")
                },
                style = MaterialTheme.typography.bodySmall,
                color = MabiColors.Slate,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val connected = state.connection !is RealtimeConnectionState.Idle && state.connection !is RealtimeConnectionState.Unavailable
            MabiButton(
                text = stringResource(if (connected) R.string.realtime_disconnect else R.string.realtime_connect),
                onClick = if (connected) onDisconnect else onConnect,
                style = if (connected) MabiButtonStyle.Ghost else MabiButtonStyle.Primary,
                modifier = Modifier.weight(1f),
            )
            MabiButton(
                text = stringResource(if (state.subscribed) R.string.realtime_unsubscribe else R.string.realtime_subscribe),
                onClick = onToggleSubscription,
                style = MabiButtonStyle.Dark,
                modifier = Modifier.weight(1f),
            )
        }
        MabiButton(
            text = stringResource(R.string.realtime_ping_api),
            onClick = onPingApi,
            style = MabiButtonStyle.Ghost,
            loading = state.health == HealthCheck.Running,
            modifier = Modifier.fillMaxWidth(),
        )
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(MabiColors.Navy, RoundedCornerShape(14.dp))
                .padding(10.dp),
        ) {
            items(state.log) { line ->
                Text(line, color = MabiColors.White, fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 15.sp)
            }
        }
    }
}

private fun RealtimeConnectionState.tone(): StatusTone = when (this) {
    is RealtimeConnectionState.Connected -> StatusTone.Success
    RealtimeConnectionState.Connecting, is RealtimeConnectionState.Reconnecting -> StatusTone.Warning
    is RealtimeConnectionState.Unavailable -> StatusTone.Danger
    RealtimeConnectionState.Idle -> StatusTone.Neutral
}

@Preview(showBackground = true, widthDp = 360, heightDp = 720)
@Composable
private fun RealtimeTestScreenPreview() {
    MabiGoTheme {
        RealtimeTestScreen(
            state = RealtimeTestUiState(
                apiBaseUrl = "http://10.0.2.2:8000/api/v1/",
                reverbEndpoint = "ws://10.0.2.2:8080",
                appKeyConfigured = true,
                connection = RealtimeConnectionState.Connected("123.456"),
                subscribed = true,
                eventsReceived = 1,
                log = listOf("10:00:01  EVENT ping: {\"ok\":true}", "10:00:00  subscribed to mabigo-smoke-test"),
                health = HealthCheck.Ok("2026-11-28T10:00:00+08:00"),
            ),
            onBack = {}, onConnect = {}, onDisconnect = {}, onToggleSubscription = {}, onPingApi = {},
        )
    }
}
