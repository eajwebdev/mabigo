package ph.mabinay.mabigo.driver.ui.trip

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import ph.mabinay.mabigo.core.designsystem.R as DsR
import ph.mabinay.mabigo.core.designsystem.component.MabiButton
import ph.mabinay.mabigo.core.designsystem.component.MabiButtonStyle
import ph.mabinay.mabigo.core.designsystem.component.StatusChip
import ph.mabinay.mabigo.core.designsystem.component.StatusTone
import ph.mabinay.mabigo.core.designsystem.theme.MabiColors
import ph.mabinay.mabigo.core.designsystem.theme.MabiGoTheme
import ph.mabinay.mabigo.core.location.LocationClient
import ph.mabinay.mabigo.core.map.MabiGoMap
import ph.mabinay.mabigo.core.map.rememberMabiGoCamera
import ph.mabinay.mabigo.core.model.Eta
import ph.mabinay.mabigo.core.model.GeoPoint
import ph.mabinay.mabigo.core.model.RideStatus
import ph.mabinay.mabigo.core.model.SpeedSample
import ph.mabinay.mabigo.core.model.SpeedWindow
import ph.mabinay.mabigo.core.model.format.Peso
import ph.mabinay.mabigo.core.model.format.PhPhone
import ph.mabinay.mabigo.core.network.ApiResult
import ph.mabinay.mabigo.core.network.NetworkMonitor
import ph.mabinay.mabigo.core.network.model.PassengerDto
import ph.mabinay.mabigo.core.network.model.RideDto
import ph.mabinay.mabigo.core.network.model.RidePointDto
import ph.mabinay.mabigo.core.realtime.ride.RideTracker
import ph.mabinay.mabigo.core.realtime.ride.RideUpdate
import ph.mabinay.mabigo.core.ui.ConnectionChip
import ph.mabinay.mabigo.core.ui.OfflineBanner
import ph.mabinay.mabigo.core.ui.SosHoldButton
import ph.mabinay.mabigo.core.ui.SosScreen
import ph.mabinay.mabigo.core.network.SosDelivery
import ph.mabinay.mabigo.core.network.SosSender
import ph.mabinay.mabigo.core.network.forRide
import ph.mabinay.mabigo.core.database.repository.LookupRepository
import ph.mabinay.mabigo.core.designsystem.component.ErrorState
import ph.mabinay.mabigo.core.designsystem.component.GpsOffBanner
import ph.mabinay.mabigo.core.location.LocationAccuracy
import ph.mabinay.mabigo.driver.data.DeviceAccess
import kotlinx.coroutines.Job
import android.provider.Settings
import ph.mabinay.mabigo.core.ui.ConnectionStatus
import ph.mabinay.mabigo.core.ui.UiText
import ph.mabinay.mabigo.core.ui.dial
import ph.mabinay.mabigo.core.ui.toUiText
import ph.mabinay.mabigo.driver.R
import ph.mabinay.mabigo.driver.data.DriverRides
import ph.mabinay.mabigo.driver.data.TripStep
import ph.mabinay.mabigo.driver.domain.TripRules
import ph.mabinay.mabigo.driver.ui.offer.Clock
import javax.inject.Inject

data class TripUiState(
    val ride: RideDto? = null,
    val me: GeoPoint? = null,
    val now: Long = 0,
    val busy: Boolean = false,
    val message: UiText? = null,
    val finished: Boolean = false,
    val gpsEnabled: Boolean = true,
    /** The ride could not be loaded at all (shown with Retry). */
    val loadError: UiText? = null,
    /** Driver SOS (prompt 10). */
    val sos: SosDelivery = SosDelivery.Idle,
    val lguHotline: String? = null,
    val emergencyNumber: String = "911",
    /** private-ride.{id} live over Reverb; false = polling GET /rides/{id} (catches passenger cancels). */
    val isLive: Boolean = false,
    /** No socket server configured: polling is the normal mode, so the chip shows Live while polls succeed. */
    val pollingOnly: Boolean = false,
    val isOnline: Boolean = true,
    val lastContactMillis: Long? = null,
    val serverEtaMinutes: Int? = null,
    val serverEtaAtMillis: Long? = null,
    val positionSinceServerEta: Boolean = false,
    val speed: SpeedWindow = SpeedWindow(),
) {
    val connection: ConnectionStatus
        get() = ConnectionStatus.of(isLive, isOnline, lastContactMillis?.let { ((now - it) / 1000).coerceAtLeast(0) }, pollingOnly)

    /** Heading to the pickup (accepted) or the drop-off (on trip); null otherwise. */
    val etaToPickup: Boolean?
        get() = when (ride?.status) {
            RideStatus.Accepted -> true
            RideStatus.OnTrip -> false
            else -> null
        }

    /** "About N min" from the driver's own GPS (60 s average speed), or the server's while fresh. */
    val etaMinutes: Int?
        get() {
            val r = ride ?: return null
            val toPickup = etaToPickup ?: return null
            val target = if (toPickup) r.pickup.point else r.dropoff.point
            val local = me?.let { Eta.minutes(it, target, speed.averageKmh(now), r.vehicleType) }
            return Eta.choose(serverEtaMinutes, serverEtaAtMillis, positionSinceServerEta, local, now)
        }
}

/** Trip (prompt 08 screen 6). Passenger cancellations arrive over private-ride.{id} (or polling). */
@HiltViewModel
class TripViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val rides: DriverRides,
    private val tracker: RideTracker,
    private val location: LocationClient,
    networkMonitor: NetworkMonitor,
    device: DeviceAccess,
    private val lookups: LookupRepository,
    private val sosSender: SosSender,
) : ViewModel() {
    internal var clock: Clock = Clock { System.currentTimeMillis() }
    private val rideId: Long = checkNotNull(savedStateHandle.get<Long>(ARG_RIDE_ID))
    private val _uiState = MutableStateFlow(TripUiState(now = System.currentTimeMillis()))
    val uiState: StateFlow<TripUiState> = _uiState.asStateFlow()

    private var trackJob: Job? = null

    init {
        startTracking()
        viewModelScope.launch { device.gpsEnabled.collect { on -> _uiState.update { it.copy(gpsEnabled = on) } } }
        viewModelScope.launch { lookups.config.collect { c -> _uiState.update { it.copy(lguHotline = c.lguHotline, emergencyNumber = c.emergencyNumber) } } }
        viewModelScope.launch { lookups.refreshConfig() }
        viewModelScope.launch {
            sosSender.state.collect { d -> _uiState.update { it.copy(sos = if (d.forRide(rideId)) d else SosDelivery.Idle) } }
        }
    }

    init {
        viewModelScope.launch { networkMonitor.isOnline.collect { on -> _uiState.update { it.copy(isOnline = on) } } }
        viewModelScope.launch {
            location.locationUpdates(5_000, 5f).catch { }.collect { f ->
                _uiState.update {
                    it.copy(
                        me = f.point,
                        positionSinceServerEta = true,
                        speed = it.speed + SpeedSample(f.point, f.timeMillis, f.speedMetersPerSecond?.toDouble()),
                    )
                }
            }
        }
        viewModelScope.launch {
            while (isActive) {
                _uiState.update { it.copy(now = clock.now()) }
                delay(1_000)
            }
        }
    }

    private fun startTracking() {
        trackJob?.cancel()
        trackJob = viewModelScope.launch {
            tracker.track(rideId).collect { u ->
                val at = clock.now()
                when (u) {
                    is RideUpdate.Snapshot -> _uiState.update { it.withRide(u.ride, at) }
                    is RideUpdate.StatusChanged -> {
                        _uiState.update { it.copy(lastContactMillis = at) }
                        (rides.ride(rideId) as? ApiResult.Success)?.data?.let { r -> _uiState.update { it.withRide(r, clock.now()) } }
                    }
                    is RideUpdate.DriverMoved -> _uiState.update { it.copy(lastContactMillis = at) }
                    is RideUpdate.Live -> _uiState.update { it.copy(isLive = u.isLive, pollingOnly = u.pollingOnly) }
                    is RideUpdate.FetchFailed -> _uiState.update { if (it.ride == null) it.copy(loadError = u.error.toUiText()) else it }
                }
            }
        }
    }

    fun retry() {
        _uiState.update { it.copy(loadError = null) }
        startTracking()
    }

    private fun TripUiState.withRide(r: RideDto, at: Long) =
        copy(loadError = null, ride = r, serverEtaMinutes = r.etaMinutes, serverEtaAtMillis = at, positionSinceServerEta = false, lastContactMillis = at)

    fun step(step: TripStep) = act { rides.step(rideId, step) }

    fun cancel(reason: String) = act { rides.cancel(rideId, reason) }

    private fun act(call: suspend () -> ApiResult<RideDto>) {
        if (_uiState.value.busy) return
        _uiState.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            when (val r = call()) {
                is ApiResult.Success -> _uiState.update { it.copy(busy = false, ride = r.data) }
                is ApiResult.Failure -> _uiState.update { it.copy(busy = false, message = r.error.toUiText()) }
            }
        }
    }

    /** SOS held for 2 s: current fix, else last known, else the pickup point; queued while offline. */
    fun sos() {
        sosSender.send(
            rideId,
            location = {
                runCatching { location.currentLocation(LocationAccuracy.High, 4_000) }.getOrNull()?.point
                    ?: runCatching { location.lastKnownLocation() }.getOrNull()?.point
                    ?: _uiState.value.me ?: _uiState.value.ride?.pickup?.point
            },
            call = { at -> rides.sos(rideId, at) },
        )
    }

    fun closeSos() = sosSender.dismiss()

    fun finish() = _uiState.update { it.copy(finished = true) }

    companion object {
        const val ARG_RIDE_ID = "rideId"
    }
}

/** Google Maps turn-by-turn (two-wheeler mode), falling back to any map app. */
fun navigateTo(context: Context, p: GeoPoint) {
    val nav = Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=${p.latitude},${p.longitude}&mode=l")).setPackage("com.google.android.apps.maps")
    val geo = Intent(Intent.ACTION_VIEW, Uri.parse("geo:${p.latitude},${p.longitude}?q=${p.latitude},${p.longitude}"))
    runCatching { context.startActivity(nav.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        .recoverCatching { context.startActivity(geo.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

@Composable
fun TripRoute(onDone: () -> Unit, viewModel: TripViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val camera = rememberMabiGoCamera()
    var cancelDialog by remember { mutableStateOf(false) }
    LaunchedEffect(state.finished) { if (state.finished) onDone() }
    val focus = state.me ?: state.ride?.pickup?.point
    LaunchedEffect(focus) { focus?.let { camera.animateTo(it, durationMillis = 800) } }
    TripScreen(
        state = state,
        onNavigate = { p -> navigateTo(context, p) },
        onCall = { state.ride?.passenger?.phone?.let { dial(context, it) } },
        onStep = viewModel::step,
        onCancel = { cancelDialog = true },
        onSos = viewModel::sos,
        onDone = viewModel::finish,
        onRetry = viewModel::retry,
        onTurnOnGps = { runCatching { context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } },
        map = { m ->
            val ride = state.ride
            val target = if (ride?.status == RideStatus.OnTrip) ride.dropoff.point else ride?.pickup?.point
            MabiGoMap(m, camera, userLocation = state.me, pickup = ride?.pickup?.point?.takeIf { ride.status != RideStatus.OnTrip },
                dropOff = ride?.dropoff?.point, route = listOfNotNull(state.me, target), contentPadding = PaddingValues(top = 104.dp))
        },
    )
    if (cancelDialog) DriverCancelDialog(onConfirm = { cancelDialog = false; viewModel.cancel(it) }, onDismiss = { cancelDialog = false })
    SosScreen(state.sos, hotline = state.lguHotline, emergencyNumber = state.emergencyNumber, onClose = viewModel::closeSos)
}

@Composable
fun TripScreen(
    state: TripUiState,
    onNavigate: (GeoPoint) -> Unit,
    onCall: () -> Unit,
    onStep: (TripStep) -> Unit,
    onCancel: () -> Unit,
    onSos: () -> Unit,
    onDone: () -> Unit,
    map: @Composable (Modifier) -> Unit,
    onRetry: () -> Unit = {},
    onTurnOnGps: () -> Unit = {},
) {
    val ride = state.ride
    Column(Modifier.fillMaxSize().background(MabiColors.Background)) {
        Box(Modifier.fillMaxWidth().weight(0.42f)) {
            map(Modifier.fillMaxSize())
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(10.dp).background(MabiColors.Navy, RoundedCornerShape(16.dp)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(ride?.code ?: stringResource(R.string.trip_title), style = MaterialTheme.typography.titleMedium, color = MabiColors.White, modifier = Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    // The driver's own words for the stage (the server label is written for passengers).
                    ride?.let { StatusChip(driverStatusLabel(it.status) ?: it.statusLabel ?: it.status.name, StatusTone.Brand) }
                    ConnectionChip(state.connection)
                }
            }
        }
        OfflineBanner(state.isOnline, onRetry, Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        if (!state.gpsEnabled) GpsOffBanner(onTurnOn = onTurnOnGps, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        if (ride == null) {
            Box(Modifier.fillMaxWidth().weight(0.58f), contentAlignment = Alignment.Center) {
                if (state.loadError != null) ErrorState(onRetry = onRetry, message = state.loadError.asString())
                else CircularProgressIndicator(color = MabiColors.Pink)
            }
            return@Column
        }
        val a = TripRules.actions(ride, state.now)
        Column(Modifier.fillMaxWidth().weight(0.58f).verticalScroll(rememberScrollState()).padding(16.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            state.message?.let { Text(it.asString(), color = MabiColors.Danger, modifier = Modifier.fillMaxWidth().background(MabiColors.DangerTint, RoundedCornerShape(12.dp)).padding(12.dp)) }
            state.etaMinutes?.let { eta ->
                Text(
                    stringResource(if (state.etaToPickup == true) R.string.trip_eta_pickup else R.string.trip_eta_dropoff, eta),
                    style = MaterialTheme.typography.titleMedium, color = MabiColors.Pink,
                )
            }
            PassengerCard(ride)
            when (ride.status) {
                RideStatus.Completed, RideStatus.Cancelled, RideStatus.NoShow, RideStatus.Expired -> {
                    Text(stringResource(when (ride.status) { RideStatus.Completed -> R.string.trip_done_completed; RideStatus.NoShow -> R.string.trip_done_no_show; else -> R.string.trip_done_cancelled }),
                        style = MaterialTheme.typography.titleLarge, color = MabiColors.Navy)
                    ride.fareEstimate?.takeIf { ride.status == RideStatus.Completed }?.let { Text(stringResource(R.string.trip_collect_cash, Peso.format(it)), style = MaterialTheme.typography.headlineSmall, color = MabiColors.SuccessText) }
                    MabiButton(stringResource(R.string.trip_back_home), onClick = onDone, modifier = Modifier.fillMaxWidth())
                    return@Column
                }
                else -> Unit
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MabiButton(stringResource(if (a.navigateToPickup) R.string.trip_nav_pickup else R.string.trip_nav_dropoff),
                    onClick = { onNavigate(if (a.navigateToPickup) ride.pickup.point else ride.dropoff.point) },
                    style = MabiButtonStyle.Dark, leadingIcon = DsR.drawable.ic_mabi_map, modifier = Modifier.weight(1f))
                MabiButton(stringResource(R.string.trip_call), onClick = onCall, enabled = ride.passenger?.phone != null, style = MabiButtonStyle.Ghost, leadingIcon = DsR.drawable.ic_mabi_call, modifier = Modifier.weight(1f))
            }
            if (a.canArrive) MabiButton(stringResource(R.string.trip_arrived), onClick = { onStep(TripStep.Arrived) }, loading = state.busy, modifier = Modifier.fillMaxWidth())
            if (a.canStart) MabiButton(stringResource(R.string.trip_start), onClick = { onStep(TripStep.Start) }, loading = state.busy, modifier = Modifier.fillMaxWidth())
            if (a.canComplete) MabiButton(stringResource(R.string.trip_complete), onClick = { onStep(TripStep.Complete) }, loading = state.busy, modifier = Modifier.fillMaxWidth())
            if (a.noShowVisible) {
                MabiButton(
                    if (a.noShowEnabled) stringResource(R.string.trip_no_show) else stringResource(R.string.trip_no_show_in, (a.noShowInSeconds ?: 0) / 60, (a.noShowInSeconds ?: 0) % 60),
                    onClick = { onStep(TripStep.NoShow) }, enabled = a.noShowEnabled, style = MabiButtonStyle.Ghost, modifier = Modifier.fillMaxWidth(),
                )
            }
            SosHoldButton(onActivated = onSos, modifier = Modifier.fillMaxWidth())
            if (a.canCancel) MabiButton(stringResource(R.string.trip_cancel), onClick = onCancel, style = MabiButtonStyle.Ghost, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun PassengerCard(ride: RideDto) {
    Column(Modifier.fillMaxWidth().background(MabiColors.White, RoundedCornerShape(18.dp)).padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // Pickup verification (prompt 10): the passenger name, large.
        Text(stringResource(R.string.trip_passenger_label), style = MaterialTheme.typography.labelLarge, color = MabiColors.Slate)
        Text(ride.passenger?.name ?: stringResource(R.string.trip_passenger), style = MaterialTheme.typography.headlineSmall, color = MabiColors.Navy)
        ride.passenger?.phone?.let { Text(PhPhone.display(it), style = MaterialTheme.typography.bodyMedium, color = MabiColors.Slate) }
        Text(stringResource(R.string.trip_pickup_line, ride.pickup.address ?: "", ride.pickup.details ?: ""), style = MaterialTheme.typography.bodyMedium, color = MabiColors.Ink)
        Text(stringResource(R.string.trip_dropoff_line, ride.dropoff.label ?: ride.dropoff.details ?: ""), style = MaterialTheme.typography.bodyMedium, color = MabiColors.Ink)
        Text(stringResource(R.string.offer_passengers, ride.passengerCount), style = MaterialTheme.typography.bodySmall, color = MabiColors.Slate)
        ride.note?.let { Text(stringResource(R.string.offer_note, it), style = MaterialTheme.typography.bodySmall, color = MabiColors.Ink) }
    }
}

@Composable
private fun DriverCancelDialog(onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    val reasons = listOf(
        stringResource(R.string.trip_cancel_reason_vehicle),
        stringResource(R.string.trip_cancel_reason_unreachable),
        stringResource(R.string.trip_cancel_reason_too_far),
        stringResource(R.string.trip_cancel_reason_other),
    )
    var selected by remember { mutableStateOf(reasons.first()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.trip_cancel_title)) },
        text = {
            Column {
                reasons.forEach { r ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(r == selected, role = Role.RadioButton) { selected = r }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(r == selected, null)
                        Text(r, modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(selected) }) { Text(stringResource(R.string.trip_cancel), color = MabiColors.Danger) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.trip_keep)) } },
    )
}

@Preview(widthDp = 360, heightDp = 760)
@Composable
private fun TripPreview() {
    MabiGoTheme {
        TripScreen(
            TripUiState(ride = RideDto(7, "MBG-7", RideStatus.Arrived, pickup = RidePointDto(9.73, 122.92, address = "Poblacion", details = "Chapel"),
                dropoff = RidePointDto(9.74, 122.93, label = "Market"), passenger = PassengerDto("Juan Dela Cruz", "+639171234567"),
                arrivedAt = "2026-11-28T10:00:00+08:00", noShowAllowedAt = "2026-11-28T10:05:00+08:00"), now = 0),
            {}, {}, {}, {}, {}, {}, map = { Box(it.background(MabiColors.Line)) },
        )
    }
}

@Composable
private fun driverStatusLabel(status: RideStatus): String? = when (status) {
    RideStatus.Accepted -> stringResource(R.string.trip_stage_to_pickup)
    RideStatus.Arrived -> stringResource(R.string.trip_stage_waiting)
    RideStatus.OnTrip -> stringResource(R.string.trip_stage_on_trip)
    else -> null
}
