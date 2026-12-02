package ph.mabinay.mabigo.driver.ui.offer

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import ph.mabinay.mabigo.core.designsystem.component.LightStatusBarIcons
import ph.mabinay.mabigo.core.ui.AutoOfflineBanner
import ph.mabinay.mabigo.core.designsystem.component.MabiButton
import ph.mabinay.mabigo.core.designsystem.component.MabiButtonStyle
import ph.mabinay.mabigo.core.designsystem.theme.MabiColors
import ph.mabinay.mabigo.core.designsystem.theme.MabiGoTheme
import ph.mabinay.mabigo.core.model.format.Peso
import ph.mabinay.mabigo.core.network.ApiResult
import ph.mabinay.mabigo.core.network.error.ApiError
import ph.mabinay.mabigo.core.network.model.RidePointDto
import ph.mabinay.mabigo.core.ui.UiText
import ph.mabinay.mabigo.core.ui.toUiText
import ph.mabinay.mabigo.driver.R
import ph.mabinay.mabigo.driver.data.DriverRides
import ph.mabinay.mabigo.driver.data.OfferDto
import ph.mabinay.mabigo.driver.domain.OfferCountdown
import ph.mabinay.mabigo.driver.tracking.OfferState
import ph.mabinay.mabigo.driver.tracking.OfferStore
import javax.inject.Inject

/** Seam so tests control time. */
fun interface Clock { fun now(): Long }

data class OfferUiState(
    val offer: OfferDto? = null,
    val secondsLeft: Int = 0,
    val accepting: Boolean = false,
    /** "Already taken" (another driver won), expired, or cancelled by the passenger. */
    val closedMessage: UiText? = null,
    val acceptedRideId: Long? = null,
    val finished: Boolean = false,
    val loading: Boolean = true,
)

/** Offer card (prompt 08 screen 5): 20 s countdown, Accept / Decline, "Already taken". */
@HiltViewModel
class OfferViewModel @Inject constructor(
    private val store: OfferStore,
    private val rides: DriverRides,
) : ViewModel() {
    internal var clock: Clock = Clock { System.currentTimeMillis() }
    private val _uiState = MutableStateFlow(OfferUiState())
    val uiState: StateFlow<OfferUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            // Opened from a notification while the socket was down: ask the API.
            if (store.current.value == null) (rides.currentOffer() as? ApiResult.Success)?.data?.let { store.show(it, clock.now()) }
            if (store.current.value == null) _uiState.update { it.copy(loading = false, finished = true) }
            store.current.collect { s -> s?.let(::onState) }
        }
        viewModelScope.launch {
            while (isActive) {
                tick()
                delay(1_000)
            }
        }
    }

    private fun onState(s: OfferState) {
        _uiState.update {
            it.copy(
                offer = s.offer,
                loading = false,
                secondsLeft = OfferCountdown.secondsLeft(s.offer, s.receivedAtMillis, clock.now()),
                closedMessage = it.closedMessage ?: s.closedReason?.let(::closedText),
            )
        }
    }

    internal fun tick() {
        val s = store.current.value ?: return
        val left = OfferCountdown.secondsLeft(s.offer, s.receivedAtMillis, clock.now())
        _uiState.update { it.copy(secondsLeft = left) }
        if (left == 0 && _uiState.value.acceptedRideId == null && !_uiState.value.accepting && _uiState.value.closedMessage == null) {
            _uiState.update { it.copy(closedMessage = UiText.Res(R.string.offer_expired)) }
        }
    }

    fun accept() {
        val offer = _uiState.value.offer ?: return
        if (_uiState.value.accepting || _uiState.value.closedMessage != null) return
        _uiState.update { it.copy(accepting = true) }
        store.silence()
        viewModelScope.launch {
            when (val r = rides.accept(offer.rideId)) {
                is ApiResult.Success -> {
                    store.clear()
                    _uiState.update { it.copy(accepting = false, acceptedRideId = r.data.id) }
                }
                is ApiResult.Failure -> _uiState.update { it.copy(accepting = false, closedMessage = acceptError(r.error)) }
            }
        }
    }

    fun decline() {
        val offer = _uiState.value.offer
        store.clear()
        _uiState.update { it.copy(finished = true) }
        if (offer != null && _uiState.value.closedMessage == null) viewModelScope.launch { rides.decline(offer.rideId) }
    }

    fun dismiss() {
        store.clear()
        _uiState.update { it.copy(finished = true) }
    }

    private fun closedText(reason: String): UiText = when (reason) {
        "taken" -> UiText.Res(R.string.offer_taken)
        "cancelled" -> UiText.Res(R.string.offer_cancelled)
        else -> UiText.Res(R.string.offer_expired)
    }

    companion object {
        fun acceptError(e: ApiError): UiText = when (e.code) {
            "ALREADY_TAKEN" -> UiText.Res(R.string.offer_taken)
            "OFFER_EXPIRED" -> UiText.Res(R.string.offer_expired)
            "DRIVER_BUSY" -> UiText.Res(R.string.offer_busy)
            "NOT_OFFERED" -> UiText.Res(R.string.offer_not_offered)
            else -> e.toUiText()
        }
    }
}

@Composable
fun OfferRoute(onAccepted: (Long) -> Unit, onDone: () -> Unit, viewModel: OfferViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.acceptedRideId) { state.acceptedRideId?.let(onAccepted) }
    LaunchedEffect(state.finished) { if (state.finished) onDone() }
    OfferScreen(state, viewModel::accept, viewModel::decline, viewModel::dismiss)
}

@Composable
fun OfferScreen(state: OfferUiState, onAccept: () -> Unit, onDecline: () -> Unit, onDismiss: () -> Unit) {
    val offer = state.offer
    LightStatusBarIcons()
    Column(Modifier.fillMaxSize().background(MabiColors.Navy).statusBarsPadding().navigationBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AutoOfflineBanner()
        if (offer == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = MabiColors.Pink) }
            return@Column
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.offer_title), style = MaterialTheme.typography.headlineSmall, color = MabiColors.White, modifier = Modifier.weight(1f))
            Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(progress = { state.secondsLeft / offer.timeoutSeconds.toFloat() }, color = MabiColors.BrightPink, trackColor = MabiColors.DeepNavy, strokeWidth = 6.dp, modifier = Modifier.size(72.dp))
                Text("${state.secondsLeft}", style = MaterialTheme.typography.headlineMedium, color = MabiColors.White)
            }
        }
        // Tiles + trip details scroll together on small phones; Accept/Decline stay at the bottom.
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // The three numbers a driver decides on, big enough to read at a glance in sunlight.
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val toPickup = offer.distanceToPickupKm
                Tile(
                    value = if (toPickup != null && toPickup < 0.1) stringResource(R.string.offer_here) else stringResource(R.string.offer_km, toPickup ?: 0.0),
                    label = stringResource(R.string.offer_tile_pickup),
                    modifier = Modifier.weight(1f),
                )
                offer.estDistanceKm?.let { Tile(stringResource(R.string.offer_km, it), stringResource(R.string.offer_tile_trip), Modifier.weight(1f)) }
                offer.fareEstimate?.let { Tile(Peso.format(it), stringResource(R.string.offer_tile_fare), Modifier.weight(1f), highlight = true) }
            }
            Column(
                Modifier.fillMaxWidth().background(MabiColors.White, RoundedCornerShape(22.dp)).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Stop(MabiColors.Success, stringResource(R.string.offer_pickup), offer.pickup.address ?: stringResource(R.string.offer_pickup_pin), offer.pickup.details)
                Stop(MabiColors.Pink, stringResource(R.string.offer_dropoff), offer.dropoff.label ?: offer.dropoff.details ?: stringResource(R.string.offer_dropoff_pin), offer.dropoff.details?.takeIf { offer.dropoff.label != null })
                Text(
                    stringResource(R.string.offer_passengers, offer.passengerCount),
                    style = MaterialTheme.typography.titleMedium,
                    color = MabiColors.Navy,
                    modifier = Modifier.background(MabiColors.Background, RoundedCornerShape(10.dp)).padding(horizontal = 12.dp, vertical = 6.dp),
                )
                offer.note?.let {
                    Text(
                        stringResource(R.string.offer_note, it),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MabiColors.Ink,
                        modifier = Modifier.fillMaxWidth().background(MabiColors.AmberTint, RoundedCornerShape(12.dp)).padding(12.dp),
                    )
                }
            }
        }
        val closed = state.closedMessage
        if (closed != null) {
            Text(closed.asString(), style = MaterialTheme.typography.titleLarge, color = MabiColors.White, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().background(MabiColors.Danger, RoundedCornerShape(14.dp)).padding(14.dp))
            MabiButton(stringResource(R.string.offer_back_home), onClick = onDismiss, style = MabiButtonStyle.Ghost, modifier = Modifier.fillMaxWidth())
        } else {
            MabiButton(stringResource(R.string.offer_accept), onClick = onAccept, loading = state.accepting, modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp))
            MabiButton(stringResource(R.string.offer_decline), onClick = onDecline, enabled = !state.accepting, style = MabiButtonStyle.Ghost, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun Tile(value: String, label: String, modifier: Modifier, highlight: Boolean = false) {
    Column(
        modifier
            .background(if (highlight) MabiColors.SuccessTint else MabiColors.DeepNavy, RoundedCornerShape(16.dp))
            .padding(vertical = 12.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = if (highlight) MabiColors.SuccessText else MabiColors.White, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelMedium, color = if (highlight) MabiColors.Navy else MabiColors.White.copy(alpha = 0.8f))
    }
}

/** One end of the trip, with a coloured dot like on the map (green pickup, pink drop-off). */
@Composable
private fun Stop(dot: Color, label: String, value: String, extra: String?) {
    Row {
        Box(Modifier.padding(top = 4.dp).size(12.dp).background(dot, CircleShape))
        Spacer(Modifier.width(12.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MabiColors.Slate)
            Text(value, style = MaterialTheme.typography.titleLarge, color = MabiColors.Navy)
            extra?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = MabiColors.Ink) }
        }
    }
}

@Preview(widthDp = 360, heightDp = 720)
@Composable
private fun OfferPreview() {
    MabiGoTheme {
        OfferScreen(
            OfferUiState(
                loading = false, secondsLeft = 14,
                offer = OfferDto(7, pickup = RidePointDto(9.73, 122.92, address = "Poblacion", details = "Near the chapel"), dropoff = RidePointDto(9.74, 122.93, label = "Public Market"),
                    passengerCount = 2, note = "May dala akong bigas", distanceToPickupKm = 1.2, estDistanceKm = 3.4, fareEstimate = 45.0),
            ),
            {}, {}, {},
        )
    }
}
