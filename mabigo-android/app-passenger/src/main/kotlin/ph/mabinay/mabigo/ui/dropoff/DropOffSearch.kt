package ph.mabinay.mabigo.ui.dropoff

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ph.mabinay.mabigo.R
import ph.mabinay.mabigo.core.database.repository.LookupRepository
import ph.mabinay.mabigo.core.designsystem.R as DsR
import ph.mabinay.mabigo.core.designsystem.component.EmptyState
import ph.mabinay.mabigo.core.designsystem.component.ErrorState
import ph.mabinay.mabigo.core.designsystem.component.MabiTextField
import ph.mabinay.mabigo.core.designsystem.theme.MabiColors
import ph.mabinay.mabigo.core.designsystem.theme.MabiGoTheme
import ph.mabinay.mabigo.core.model.Barangay
import ph.mabinay.mabigo.core.model.DropOff
import ph.mabinay.mabigo.core.model.GeoPoint
import ph.mabinay.mabigo.core.model.Place
import ph.mabinay.mabigo.core.network.ApiResult
import ph.mabinay.mabigo.core.network.NetworkMonitor
import ph.mabinay.mabigo.data.BookingDraftStore
import ph.mabinay.mabigo.core.ui.OfflineBanner
import ph.mabinay.mabigo.core.ui.ScreenHeader
import ph.mabinay.mabigo.core.ui.UiText
import ph.mabinay.mabigo.core.ui.toUiText
import javax.inject.Inject

data class DropOffSearchUiState(
    val query: String = "",
    val results: List<DropOff> = emptyList(),
    val loading: Boolean = true,
    val error: UiText? = null,
    val isOnline: Boolean = true,
    val done: Boolean = false,
)

/** Search places + barangays (cached in Room) or choose a point on the map. */
@OptIn(FlowPreview::class)
@HiltViewModel
class DropOffSearchViewModel @Inject constructor(
    private val lookups: LookupRepository,
    private val draftStore: BookingDraftStore,
    networkMonitor: NetworkMonitor,
) : ViewModel() {
    private val _uiState = MutableStateFlow(DropOffSearchUiState())
    val uiState: StateFlow<DropOffSearchUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch { networkMonitor.isOnline.collect { on -> _uiState.update { it.copy(isOnline = on) } } }
        viewModelScope.launch {
            _uiState.map { it.query }.distinctUntilChanged().debounce(250).collectLatest { search(it) }
        }
        viewModelScope.launch {
            if (lookups.searchDropOffs("", 1).isEmpty()) refresh()
        }
    }

    private suspend fun search(query: String) {
        val results = lookups.searchDropOffs(query)
        _uiState.update { it.copy(results = results, loading = false) }
    }

    fun refresh() {
        _uiState.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            when (val r = lookups.refreshLists()) {
                is ApiResult.Success -> search(_uiState.value.query)
                is ApiResult.Failure -> _uiState.update { it.copy(loading = false, error = r.error.toUiText()) }
            }
        }
    }

    fun onQueryChange(value: String) = _uiState.update { it.copy(query = value) }

    fun select(dropOff: DropOff) {
        draftStore.update { it.copy(dropOff = dropOff, pickingDropOffOnMap = false) }
        _uiState.update { it.copy(done = true) }
    }

    fun chooseOnMap() {
        draftStore.update { it.copy(pickingDropOffOnMap = true) }
        _uiState.update { it.copy(done = true) }
    }
}

@Composable
fun DropOffSearchRoute(onDone: () -> Unit, viewModel: DropOffSearchViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.done) { if (state.done) onDone() }
    DropOffSearchScreen(state, onDone, viewModel::onQueryChange, viewModel::select, viewModel::chooseOnMap, viewModel::refresh)
}

@Composable
fun DropOffSearchScreen(
    state: DropOffSearchUiState,
    onBack: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSelect: (DropOff) -> Unit,
    onChooseOnMap: () -> Unit,
    onRetry: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(MabiColors.Background)) {
        ScreenHeader(stringResource(R.string.dropoff_title), onBack)
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OfflineBanner(state.isOnline, onRetry)
            MabiTextField(
                value = state.query,
                onValueChange = onQueryChange,
                label = stringResource(R.string.dropoff_search),
                placeholder = stringResource(R.string.dropoff_search_hint),
                leadingIcon = DsR.drawable.ic_mabi_search,
            )
            ResultRow(
                icon = DsR.drawable.ic_mabi_map,
                title = stringResource(R.string.dropoff_choose_on_map),
                subtitle = stringResource(R.string.dropoff_choose_on_map_hint),
                onClick = onChooseOnMap,
            )
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                state.loading -> CircularProgressIndicator(color = MabiColors.Pink, modifier = Modifier.align(Alignment.Center))
                state.error != null && state.results.isEmpty() ->
                    ErrorState(onRetry = onRetry, message = state.error.asString(), modifier = Modifier.align(Alignment.Center))
                state.results.isEmpty() -> EmptyState(
                    title = stringResource(R.string.dropoff_empty_title),
                    message = stringResource(R.string.dropoff_empty_body),
                    actionLabel = stringResource(R.string.dropoff_choose_on_map),
                    onAction = onChooseOnMap,
                    modifier = Modifier.align(Alignment.Center),
                )
                else -> {
                    // Two labelled groups: landmarks people name first, then every barangay.
                    val places = state.results.filterIsInstance<DropOff.AtPlace>()
                    val barangays = state.results.filterIsInstance<DropOff.AtBarangay>()
                    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp).navigationBarsPadding()) {
                        if (places.isNotEmpty()) {
                            item(key = "h-places") { SectionHeader(stringResource(R.string.dropoff_section_places), places.size) }
                            items(places, key = { it.key() }) { item ->
                                ResultRow(
                                    icon = DsR.drawable.ic_mabi_place,
                                    title = item.label,
                                    subtitle = item.place.barangayName?.let { stringResource(R.string.dropoff_place_in, it) }
                                        ?: stringResource(R.string.dropoff_place),
                                    onClick = { onSelect(item) },
                                )
                                HorizontalDivider(color = MabiColors.Line)
                            }
                        }
                        if (barangays.isNotEmpty()) {
                            item(key = "h-barangays") { SectionHeader(stringResource(R.string.dropoff_section_barangays), barangays.size) }
                            items(barangays, key = { it.key() }) { item ->
                                ResultRow(
                                    icon = DsR.drawable.ic_mabi_map,
                                    title = item.label,
                                    subtitle = null,
                                    onClick = { onSelect(item) },
                                )
                                HorizontalDivider(color = MabiColors.Line)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun DropOff.key(): String = when (this) {
    is DropOff.AtPlace -> "p${place.id}"
    is DropOff.AtBarangay -> "b${barangay.id}"
    is DropOff.Pin -> "pin$point"
}

@Composable
private fun SectionHeader(title: String, count: Int) {
    Text(
        "$title · $count",
        style = MaterialTheme.typography.labelLarge,
        color = MabiColors.Slate,
        modifier = Modifier.fillMaxWidth().background(MabiColors.Background).padding(top = 14.dp, bottom = 6.dp, start = 4.dp),
    )
}

@Composable
private fun ResultRow(icon: Int, title: String, subtitle: String?, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .background(MabiColors.White, RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), null, tint = MabiColors.Pink, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MabiColors.Navy)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MabiColors.Slate) }
        }
    }
}

@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun DropOffSearchPreview() {
    MabiGoTheme {
        DropOffSearchScreen(
            state = DropOffSearchUiState(
                loading = false,
                results = listOf(
                    DropOff.AtPlace(Place(1, "Mabinay Public Market", 1, null, GeoPoint(9.73, 122.92), "Poblacion")),
                    DropOff.AtBarangay(Barangay(2, "Bagtic", GeoPoint(9.74, 122.93))),
                ),
            ),
            onBack = {}, onQueryChange = {}, onSelect = {}, onChooseOnMap = {}, onRetry = {},
        )
    }
}
