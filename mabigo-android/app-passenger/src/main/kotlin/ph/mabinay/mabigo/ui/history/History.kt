package ph.mabinay.mabigo.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ph.mabinay.mabigo.R
import ph.mabinay.mabigo.core.designsystem.component.EmptyState
import ph.mabinay.mabigo.core.designsystem.component.ErrorState
import ph.mabinay.mabigo.core.designsystem.component.MabiButton
import ph.mabinay.mabigo.core.designsystem.component.MabiButtonStyle
import ph.mabinay.mabigo.core.designsystem.component.StatusChip
import ph.mabinay.mabigo.core.designsystem.component.StatusTone
import ph.mabinay.mabigo.core.designsystem.theme.MabiColors
import ph.mabinay.mabigo.core.designsystem.theme.MabiGoTheme
import ph.mabinay.mabigo.core.model.RideStatus
import ph.mabinay.mabigo.core.network.ApiResult
import ph.mabinay.mabigo.core.network.NetworkMonitor
import ph.mabinay.mabigo.core.network.error.ApiError
import ph.mabinay.mabigo.core.network.model.RideDto
import ph.mabinay.mabigo.data.RideRepository
import ph.mabinay.mabigo.core.ui.OfflineBanner
import ph.mabinay.mabigo.core.ui.ScreenHeader
import ph.mabinay.mabigo.ui.ride.sampleRide
import ph.mabinay.mabigo.core.model.format.Dates
import ph.mabinay.mabigo.core.model.format.Peso
import ph.mabinay.mabigo.core.ui.UiText
import ph.mabinay.mabigo.core.ui.toUiText
import javax.inject.Inject

data class HistoryUiState(
    val rides: List<RideDto> = emptyList(),
    val loading: Boolean = true,
    val loadingMore: Boolean = false,
    val page: Int = 0,
    val lastPage: Int = 1,
    val error: UiText? = null,
    val offline: Boolean = false,
    val isOnline: Boolean = true,
) {
    val canLoadMore: Boolean get() = page < lastPage
}

/** Rides booked on this phone (`GET /rides` with the guest token). */
@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val rides: RideRepository,
    networkMonitor: NetworkMonitor,
) : ViewModel() {
    private val _uiState = MutableStateFlow(HistoryUiState())
    val uiState: StateFlow<HistoryUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch { networkMonitor.isOnline.collect { on -> _uiState.update { it.copy(isOnline = on) } } }
        refresh()
    }

    fun refresh() {
        _uiState.update { it.copy(loading = true, error = null, offline = false) }
        viewModelScope.launch { load(1) }
    }

    fun loadMore() {
        val s = _uiState.value
        if (!s.canLoadMore || s.loadingMore) return
        _uiState.update { it.copy(loadingMore = true) }
        viewModelScope.launch { load(s.page + 1) }
    }

    private suspend fun load(page: Int) {
        when (val r = rides.history(page)) {
            is ApiResult.Success -> _uiState.update {
                it.copy(
                    rides = if (page == 1) r.data.data else it.rides + r.data.data,
                    page = r.data.meta?.currentPage ?: page,
                    lastPage = r.data.meta?.lastPage ?: page,
                    loading = false,
                    loadingMore = false,
                )
            }
            is ApiResult.Failure -> _uiState.update {
                it.copy(
                    loading = false,
                    loadingMore = false,
                    error = r.error.toUiText(),
                    offline = r.error == ApiError.Network || r.error == ApiError.Timeout,
                )
            }
        }
    }
}

@Composable
fun HistoryRoute(onBack: () -> Unit, onOpenRide: (Long) -> Unit, viewModel: HistoryViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HistoryScreen(state, onBack, onOpenRide, viewModel::refresh, viewModel::loadMore)
}

@Composable
fun HistoryScreen(state: HistoryUiState, onBack: () -> Unit, onOpenRide: (Long) -> Unit, onRetry: () -> Unit, onLoadMore: () -> Unit) {
    Column(Modifier.fillMaxSize().background(MabiColors.Background)) {
        ScreenHeader(stringResource(R.string.history_title), onBack)
        OfflineBanner(state.isOnline, onRetry, Modifier.padding(16.dp))
        Box(Modifier.fillMaxSize()) {
            when {
                state.loading -> CircularProgressIndicator(color = MabiColors.Pink, modifier = Modifier.align(Alignment.Center))
                state.error != null && state.rides.isEmpty() -> ErrorState(
                    onRetry = onRetry,
                    title = stringResource(if (state.offline) R.string.history_offline_title else R.string.history_error_title),
                    message = state.error.asString(),
                    modifier = Modifier.align(Alignment.Center),
                )
                state.rides.isEmpty() -> EmptyState(
                    title = stringResource(R.string.history_empty_title),
                    message = stringResource(R.string.history_empty_body),
                    modifier = Modifier.align(Alignment.Center),
                )
                else -> LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(state.rides, key = { it.id }) { ride -> HistoryItem(ride, onClick = { onOpenRide(ride.id) }) }
                    if (state.canLoadMore) {
                        item {
                            MabiButton(
                                stringResource(R.string.history_load_more),
                                onClick = onLoadMore,
                                style = MabiButtonStyle.Ghost,
                                loading = state.loadingMore,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryItem(ride: RideDto, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(MabiColors.White, RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(Dates.display(ride.createdAt) ?: "", style = MaterialTheme.typography.labelMedium, color = MabiColors.Slate, modifier = Modifier.weight(1f))
            StatusChip(ride.statusLabel ?: ride.status.name, ride.status.tone())
        }
        Text(
            ride.dropoff.label ?: ride.dropoff.details ?: stringResource(R.string.ride_dropoff),
            style = MaterialTheme.typography.titleSmall,
            color = MabiColors.Navy,
        )
        Text(
            stringResource(R.string.history_from, ride.pickup.address ?: stringResource(R.string.ride_pickup)),
            style = MaterialTheme.typography.bodySmall,
            color = MabiColors.Slate,
            maxLines = 1,
        )
        Row {
            ride.driver?.name?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MabiColors.Ink, modifier = Modifier.weight(1f)) }
            ride.fareEstimate?.let { Text(Peso.format(it), style = MaterialTheme.typography.labelLarge, color = MabiColors.Pink) }
        }
    }
}

private fun RideStatus.tone() = when (this) {
    RideStatus.Completed -> StatusTone.Success
    RideStatus.Searching -> StatusTone.Warning
    RideStatus.Accepted, RideStatus.Arrived, RideStatus.OnTrip -> StatusTone.Brand
    RideStatus.Cancelled, RideStatus.NoShow -> StatusTone.Danger
    RideStatus.Expired -> StatusTone.Neutral
}

@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun HistoryPreview() {
    MabiGoTheme {
        HistoryScreen(HistoryUiState(rides = listOf(sampleRide(RideStatus.Completed)), loading = false), {}, {}, {}, {})
    }
}
