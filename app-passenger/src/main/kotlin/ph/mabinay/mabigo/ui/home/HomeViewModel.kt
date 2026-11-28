package ph.mabinay.mabigo.ui.home

import ph.mabinay.mabigo.core.ui.R as UiR
import androidx.activity.result.IntentSenderRequest
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ph.mabinay.mabigo.R
import ph.mabinay.mabigo.core.database.repository.LookupRepository
import ph.mabinay.mabigo.core.location.GpsCheckResult
import ph.mabinay.mabigo.core.location.LocationPermissionStatus
import ph.mabinay.mabigo.core.model.DropOff
import ph.mabinay.mabigo.core.model.GeoPoint
import ph.mabinay.mabigo.core.model.LocationFix
import ph.mabinay.mabigo.core.model.VehicleType
import ph.mabinay.mabigo.core.network.ApiResult
import ph.mabinay.mabigo.core.network.NetworkMonitor
import ph.mabinay.mabigo.data.AddressResolver
import ph.mabinay.mabigo.data.BookingDraft
import ph.mabinay.mabigo.data.BookingDraftStore
import ph.mabinay.mabigo.data.BookingRequest
import ph.mabinay.mabigo.data.GuestRepository
import ph.mabinay.mabigo.data.LocationAccess
import ph.mabinay.mabigo.data.RideRepository
import ph.mabinay.mabigo.util.BookingFailure
import ph.mabinay.mabigo.core.model.format.Peso
import ph.mabinay.mabigo.core.model.format.PhPhone
import ph.mabinay.mabigo.core.ui.UiText
import javax.inject.Inject

data class HomeUiState(
    val permission: LocationPermissionStatus = LocationPermissionStatus.Denied,
    val gpsEnabled: Boolean = true,
    val isOnline: Boolean = true,
    val user: LocationFix? = null,
    val pickupLabel: String? = null,
    val draft: BookingDraft = BookingDraft(),
    val maxPassengers: Int = 2,
    val nearbyDrivers: Int? = null,
    val fareRange: String? = null,
    val distanceKm: Double? = null,
    val booking: Boolean = false,
    val message: UiText? = null,
    val passengerError: UiText? = null,
    val blockedMessage: UiText? = null,
    val guestName: String? = null,
    val guestPhone: String? = null,
    val lguHotline: String? = null,
) {
    val canBook: Boolean get() = draft.pickup != null && draft.dropOff != null && !booking && blockedMessage == null
}

sealed interface HomeEvent {
    data class OpenRide(val rideId: Long) : HomeEvent
    data class LaunchGpsDialog(val request: IntentSenderRequest) : HomeEvent
    data object OpenLocationSettings : HomeEvent
}

/** Home / Book (prompt 07 screen 2). */
@OptIn(FlowPreview::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val location: LocationAccess,
    private val lookups: LookupRepository,
    private val rides: RideRepository,
    private val guests: GuestRepository,
    private val addresses: AddressResolver,
    private val draftStore: BookingDraftStore,
    networkMonitor: NetworkMonitor,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState(permission = location.permission()))
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val _events = Channel<HomeEvent>(Channel.BUFFERED)
    val events: Flow<HomeEvent> = _events.receiveAsFlow()

    private var locationJob: Job? = null
    private val refreshTick = MutableStateFlow(0)

    init {
        viewModelScope.launch { draftStore.draft.collect { d -> _uiState.update { it.copy(draft = d) } } }
        viewModelScope.launch {
            lookups.config.collect { cfg ->
                _uiState.update { it.copy(maxPassengers = cfg.maxPassengersFor(it.draft.vehicle), lguHotline = cfg.lguHotline) }
                clampPassengers()
            }
        }
        viewModelScope.launch {
            networkMonitor.isOnline.collect { on ->
                val cameBack = on && !_uiState.value.isOnline
                _uiState.update { it.copy(isOnline = on) }
                if (cameBack) retry()
            }
        }
        viewModelScope.launch { location.gpsEnabled.collect { on -> _uiState.update { it.copy(gpsEnabled = on) }; if (on) startLocation() } }
        viewModelScope.launch {
            guests.profile.collect { p -> _uiState.update { it.copy(guestName = p?.name, guestPhone = p?.mobile?.let(PhPhone::display)) } }
        }
        // Pickup label (Google Geocoder, else nearest barangay) + nearby driver count.
        viewModelScope.launch {
            combine(draftStore.draft.map { it.pickup to it.vehicle }.distinctUntilChanged(), refreshTick) { v, _ -> v }.debounce(DEBOUNCE_MS).collectLatest { (pickup, vehicle) ->
                if (pickup == null) return@collectLatest
                _uiState.update { it.copy(pickupLabel = addresses.labelFor(pickup) ?: it.pickupLabel) }
                val count = rides.nearbyDriverCount(pickup, vehicle)
                _uiState.update { it.copy(nearbyDrivers = (count as? ApiResult.Success)?.data) }
            }
        }
        // Fare range from the LGU fare matrix.
        viewModelScope.launch {
            combine(draftStore.draft.map { Triple(it.pickup, it.dropOff?.point, it.vehicle) }.distinctUntilChanged(), refreshTick) { v, _ -> v }.debounce(DEBOUNCE_MS)
                .collectLatest { (from, to, vehicle) ->
                    if (from == null || to == null) {
                        _uiState.update { it.copy(fareRange = null, distanceKm = null) }
                        return@collectLatest
                    }
                    when (val r = rides.fareEstimate(vehicle, from, to)) {
                        is ApiResult.Success -> _uiState.update {
                            it.copy(fareRange = Peso.range(r.data.fareLow ?: r.data.fare, r.data.fareHigh ?: r.data.fare), distanceKm = r.data.distanceKm)
                        }
                        is ApiResult.Failure -> _uiState.update { it.copy(fareRange = null) }
                    }
                }
        }
        viewModelScope.launch { lookups.refreshConfig() }
        viewModelScope.launch { lookups.refreshLists() }
        startLocation()
    }

    fun onPermissionResult(status: LocationPermissionStatus) {
        _uiState.update { it.copy(permission = status) }
        startLocation()
    }

    /** Re-checks permission when the screen resumes (user may have changed it in Settings). */
    fun onResume() {
        val status = location.permission()
        if (status != _uiState.value.permission) onPermissionResult(status)
    }

    private fun startLocation() {
        if (location.permission() == LocationPermissionStatus.Denied) return
        if (locationJob?.isActive == true) return
        locationJob = viewModelScope.launch {
            location.current()?.let(::onFix)
            location.updates().catch { }.collect(::onFix)
        }
    }

    private fun onFix(fix: LocationFix) {
        _uiState.update { it.copy(user = fix) }
        draftStore.update { d -> if (d.pickupMovedByUser) d else d.copy(pickup = fix.point) }
    }

    fun onTurnOnGps() {
        viewModelScope.launch {
            when (val r = location.checkGps()) {
                is GpsCheckResult.Resolvable -> _events.send(HomeEvent.LaunchGpsDialog(r.request))
                GpsCheckResult.Unavailable -> _events.send(HomeEvent.OpenLocationSettings)
                GpsCheckResult.Enabled -> _uiState.update { it.copy(gpsEnabled = true) }
            }
        }
    }

    fun onPickupMoved(point: GeoPoint) = draftStore.update { it.copy(pickup = point, pickupMovedByUser = true) }

    /** "Use my location" button: pickup follows GPS again. */
    fun onUseMyLocation() {
        val fix = _uiState.value.user
        draftStore.update { it.copy(pickupMovedByUser = false, pickup = fix?.point ?: it.pickup) }
        startLocation()
    }

    fun onMapClick(point: GeoPoint) {
        val d = draftStore.draft.value
        when {
            d.pickingDropOffOnMap -> {
                draftStore.update { it.copy(dropOff = DropOff.Pin(point, ""), pickingDropOffOnMap = false) }
                viewModelScope.launch {
                    val label = addresses.labelFor(point).orEmpty()
                    draftStore.update { cur -> if ((cur.dropOff as? DropOff.Pin)?.point == point) cur.copy(dropOff = DropOff.Pin(point, label)) else cur }
                }
            }
            d.pickup == null -> onPickupMoved(point)
        }
    }

    fun cancelChoosingOnMap() = draftStore.update { it.copy(pickingDropOffOnMap = false) }

    fun clearDropOff() = draftStore.update { it.copy(dropOff = null) }

    fun onPickupDetailsChange(value: String) = draftStore.update { it.copy(pickupDetails = value.take(255)) }

    fun onNoteChange(value: String) = draftStore.update { it.copy(note = value.take(255)) }

    fun onVehicleChange(type: VehicleType) {
        draftStore.update { it.copy(vehicle = type) }
        _uiState.update { it.copy(maxPassengers = lookups.config.value.maxPassengersFor(type), passengerError = null) }
        clampPassengers()
    }

    fun onPassengersChange(delta: Int) {
        val max = _uiState.value.maxPassengers
        draftStore.update { it.copy(passengers = (it.passengers + delta).coerceIn(1, max)) }
        _uiState.update { it.copy(passengerError = null) }
    }

    private fun clampPassengers() {
        val max = _uiState.value.maxPassengers
        draftStore.update { if (it.passengers > max) it.copy(passengers = max) else it }
    }

    fun dismissMessage() = _uiState.update { it.copy(message = null) }

    fun book() {
        val s = _uiState.value
        val d = s.draft
        val pickup = d.pickup
        val dropOff = d.dropOff
        if (pickup == null) {
            _uiState.update { it.copy(message = UiText.Res(R.string.home_error_no_pickup)) }
            return
        }
        if (dropOff == null) {
            _uiState.update { it.copy(message = UiText.Res(R.string.home_error_no_dropoff)) }
            return
        }
        _uiState.update { it.copy(booking = true, message = null, passengerError = null) }
        viewModelScope.launch {
            val request = BookingRequest(d.vehicle, pickup, s.pickupLabel, d.pickupDetails, dropOff, d.passengers, d.note)
            when (val r = rides.book(request)) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(booking = false) }
                    _events.send(HomeEvent.OpenRide(r.data.ride.id))
                }
                is ApiResult.Failure -> onBookingFailed(BookingFailure.from(r.error))
            }
        }
    }

    private suspend fun onBookingFailed(failure: BookingFailure) {
        _uiState.update { it.copy(booking = false) }
        when (failure) {
            is BookingFailure.Blocked -> _uiState.update { it.copy(blockedMessage = failure.message) }
            BookingFailure.ActiveRideExists -> {
                val active = (rides.activeRide() as? ApiResult.Success)?.data
                if (active != null) _events.send(HomeEvent.OpenRide(active.id))
                else _uiState.update { it.copy(message = UiText.Res(UiR.string.error_active_ride)) }
            }
            is BookingFailure.TooManyPassengers -> _uiState.update { it.copy(passengerError = failure.message) }
            BookingFailure.NoInternet -> _uiState.update { it.copy(message = UiText.Res(UiR.string.error_no_internet)) }
            is BookingFailure.Other -> _uiState.update { it.copy(message = failure.message) }
        }
    }

    fun retry() {
        viewModelScope.launch { lookups.refreshConfig() }
        viewModelScope.launch { lookups.refreshLists() }
        refreshTick.update { it + 1 }
    }

    /** Clears the blocked notice once the passenger has read it (the API will still refuse). */
    fun dismissBlocked() = _uiState.update { it.copy(blockedMessage = null) }

    private companion object {
        const val DEBOUNCE_MS = 400L
    }
}
