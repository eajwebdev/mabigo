package ph.mabinay.mabigo.ui.home

import ph.mabinay.mabigo.core.ui.R as UiR
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ph.mabinay.mabigo.R
import ph.mabinay.mabigo.core.designsystem.R as DsR
import ph.mabinay.mabigo.core.designsystem.brand.MabiGoLogoHorizontal
import ph.mabinay.mabigo.core.designsystem.component.GpsOffBanner
import ph.mabinay.mabigo.core.designsystem.component.MabiButton
import ph.mabinay.mabigo.core.designsystem.component.MabiTextField
import ph.mabinay.mabigo.core.designsystem.component.StatusChip
import ph.mabinay.mabigo.core.designsystem.component.StatusTone
import ph.mabinay.mabigo.core.designsystem.eaj.PoweredByEAJ
import ph.mabinay.mabigo.core.designsystem.theme.MabiColors
import ph.mabinay.mabigo.core.designsystem.theme.MabiGoTheme
import ph.mabinay.mabigo.core.location.LocationPermissionStatus
import ph.mabinay.mabigo.core.location.LocationPermissions
import ph.mabinay.mabigo.core.location.rememberGpsResolutionLauncher
import ph.mabinay.mabigo.core.location.rememberLocationPermissionRequester
import ph.mabinay.mabigo.core.map.MabiGoMap
import ph.mabinay.mabigo.core.map.rememberMabiGoCamera
import ph.mabinay.mabigo.core.model.DropOff
import ph.mabinay.mabigo.core.model.GeoPoint
import ph.mabinay.mabigo.core.model.VehicleType
import ph.mabinay.mabigo.data.BookingDraft
import ph.mabinay.mabigo.core.ui.BlockedNotice
import ph.mabinay.mabigo.core.ui.OfflineBanner

@Composable
fun HomeRoute(
    onOpenRide: (Long) -> Unit,
    onChooseDropOff: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenAbout: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val permission = rememberLocationPermissionRequester(viewModel::onPermissionResult)
    val launchGps = rememberGpsResolutionLauncher { viewModel.onResume() }
    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val camera = rememberMabiGoCamera()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onResume() }
    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is HomeEvent.OpenRide -> {
                    // Ride updates arrive as notifications in the background (Android 13+ asks first).
                    LocationPermissions.notificationPermissionOrNull()?.let { notifications.launch(it) }
                    onOpenRide(event.rideId)
                }
                is HomeEvent.LaunchGpsDialog -> launchGps(event.request)
                HomeEvent.OpenLocationSettings -> context.startActivity(
                    android.content.Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS),
                )
            }
        }
    }
    // Follow the pickup pin (GPS fix or search) unless the user is dragging it. Re-fit when the
    // panel under the map changes height (e.g. the fare row appears) so both pins stay in view.
    val dropOffPoint = state.draft.dropOff?.point
    val mapArea = if (dropOffPoint != null) camera.visibleAreaDp else null
    LaunchedEffect(state.draft.pickup, dropOffPoint, mapArea) {
        val pickup = state.draft.pickup ?: return@LaunchedEffect
        if (dropOffPoint == null) camera.animateTo(pickup) else camera.fit(listOf(pickup, dropOffPoint))
    }

    HomeScreen(
        state = state,
        onRequestPermission = permission::request,
        onTurnOnGps = viewModel::onTurnOnGps,
        onRetry = viewModel::retry,
        onUseMyLocation = viewModel::onUseMyLocation,
        onChooseDropOff = onChooseDropOff,
        onClearDropOff = viewModel::clearDropOff,
        onCancelChoosingOnMap = viewModel::cancelChoosingOnMap,
        onPickupDetailsChange = viewModel::onPickupDetailsChange,
        onVehicleChange = viewModel::onVehicleChange,
        onPassengersChange = viewModel::onPassengersChange,
        onNoteChange = viewModel::onNoteChange,
        onBook = viewModel::book,
        onOpenHistory = onOpenHistory,
        onOpenProfile = onOpenProfile,
        onOpenAbout = onOpenAbout,
        map = { modifier ->
            MabiGoMap(
                modifier = modifier,
                camera = camera,
                userLocation = state.user?.point,
                userAccuracyMeters = state.user?.accuracyMeters,
                pickup = state.draft.pickup,
                onPickupMoved = viewModel::onPickupMoved,
                dropOff = state.draft.dropOff?.point,
                route = listOfNotNull(state.draft.pickup, state.draft.dropOff?.point).takeIf { it.size == 2 }.orEmpty(),
                onMapClick = viewModel::onMapClick,
                // Below the floating top bar.
                contentPadding = PaddingValues(top = 92.dp, bottom = 14.dp),
            )
        },
    )
}

@Composable
fun HomeScreen(
    state: HomeUiState,
    onRequestPermission: () -> Unit,
    onTurnOnGps: () -> Unit,
    onRetry: () -> Unit,
    onUseMyLocation: () -> Unit,
    onChooseDropOff: () -> Unit,
    onClearDropOff: () -> Unit,
    onCancelChoosingOnMap: () -> Unit,
    onPickupDetailsChange: (String) -> Unit,
    onVehicleChange: (VehicleType) -> Unit,
    onPassengersChange: (Int) -> Unit,
    onNoteChange: (String) -> Unit,
    onBook: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenAbout: () -> Unit,
    map: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().background(MabiColors.Background)) {
        // ---------------- Map (~45%) ----------------
        Box(Modifier.fillMaxWidth().weight(0.45f)) {
            map(Modifier.fillMaxSize())
            Column(
                Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TopBar(state, onOpenHistory, onOpenProfile, onOpenAbout)
                OfflineBanner(state.isOnline, onRetry)
                if (!state.gpsEnabled && state.permission != LocationPermissionStatus.Denied) GpsOffBanner(onTurnOn = onTurnOnGps)
                if (state.draft.pickingDropOffOnMap) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(MabiColors.Navy, RoundedCornerShape(12.dp))
                            .padding(start = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(R.string.home_tap_map_dropoff), color = MabiColors.White, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        TextButton(onClick = onCancelChoosingOnMap) { Text(stringResource(UiR.string.action_cancel), color = MabiColors.BrightPink) }
                    }
                }
            }
            if (state.permission == LocationPermissionStatus.Denied) {
                PermissionCard(onRequestPermission, Modifier.align(Alignment.BottomCenter).padding(12.dp))
            } else {
                FilledIconButton(
                    onClick = onUseMyLocation,
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = MabiColors.White, contentColor = MabiColors.Navy),
                    modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp).size(48.dp),
                ) {
                    Icon(painterResource(DsR.drawable.ic_mabi_my_location), stringResource(R.string.home_use_my_location))
                }
            }
        }

        // ---------------- Bottom sheet ----------------
        Column(
            Modifier
                .fillMaxWidth()
                .weight(0.55f)
                .offset(y = (-14).dp)
                .background(MabiColors.Background, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val blocked = state.blockedMessage
            if (blocked != null) {
                BlockedNotice(blocked.asString(), state.lguHotline)
                return@Column
            }
            PickupCard(state, onPickupDetailsChange)
            DropOffCard(state.draft, onChooseDropOff, onClearDropOff)
            VehiclePicker(state.draft.vehicle, onVehicleChange)
            PassengerStepper(state, onPassengersChange)
            MabiTextField(
                value = state.draft.note,
                onValueChange = onNoteChange,
                label = stringResource(R.string.home_note),
                placeholder = stringResource(R.string.home_note_hint),
                singleLine = false,
            )
            if (state.guestName != null) {
                Text(
                    stringResource(R.string.home_booking_as, state.guestName, state.guestPhone.orEmpty()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MabiColors.Slate,
                )
            }
            Text(stringResource(R.string.home_fare_note), style = MaterialTheme.typography.bodySmall, color = MabiColors.Slate)
        }
        // ---------------- Fare + Book: always in view ----------------
        if (state.blockedMessage == null) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(MabiColors.White)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                EstimateRow(state)
                state.message?.let {
                    Text(
                        it.asString(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MabiColors.Navy,
                        modifier = Modifier.fillMaxWidth().background(MabiColors.AmberTint, RoundedCornerShape(12.dp)).padding(12.dp),
                    )
                }
                if (state.message == null && state.nearbyDrivers == 0 && state.draft.dropOff != null) {
                    Text(
                        stringResource(R.string.home_no_drivers_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MabiColors.Navy,
                        modifier = Modifier.fillMaxWidth().background(MabiColors.AmberTint, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
                MabiButton(
                    text = stringResource(R.string.home_book),
                    onClick = onBook,
                    enabled = state.canBook || state.booking,
                    loading = state.booking,
                    modifier = Modifier.fillMaxWidth(),
                )
                // Say why the button is grey instead of leaving people guessing.
                if (!state.canBook && !state.booking) {
                    val why = when {
                        state.draft.pickup == null -> R.string.home_book_needs_pickup
                        state.draft.dropOff == null -> R.string.home_book_needs_dropoff
                        else -> null
                    }
                    why?.let {
                        Text(
                            stringResource(it),
                            style = MaterialTheme.typography.bodySmall,
                            color = MabiColors.Slate,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
        Box(Modifier.navigationBarsPadding()) { PoweredByEAJ() }
    }
}

@Composable
private fun TopBar(state: HomeUiState, onOpenHistory: () -> Unit, onOpenProfile: () -> Unit, onOpenAbout: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(MabiColors.Navy, RoundedCornerShape(16.dp))
            .padding(start = 12.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MabiGoLogoHorizontal(onDark = true, modifier = Modifier.width(104.dp))
        Spacer(Modifier.width(6.dp))
        state.nearbyDrivers?.let {
            StatusChip(
                text = stringResource(R.string.home_nearby_drivers, it),
                tone = if (it > 0) StatusTone.Success else StatusTone.Neutral,
            )
        }
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onOpenHistory) { Icon(painterResource(DsR.drawable.ic_mabi_history), stringResource(R.string.history_title), tint = MabiColors.White) }
        IconButton(onClick = onOpenProfile) { Icon(painterResource(DsR.drawable.ic_mabi_person), stringResource(R.string.profile_title), tint = MabiColors.White) }
        IconButton(onClick = onOpenAbout) { Icon(painterResource(DsR.drawable.ic_mabi_info), stringResource(R.string.about_title), tint = MabiColors.White) }
    }
}

@Composable
private fun PermissionCard(onRequest: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .background(MabiColors.White, RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(R.string.home_permission_title), style = MaterialTheme.typography.titleSmall, color = MabiColors.Navy)
        Text(stringResource(R.string.home_permission_body), style = MaterialTheme.typography.bodySmall, color = MabiColors.Slate)
        MabiButton(stringResource(R.string.home_permission_allow), onClick = onRequest, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(MabiColors.White, RoundedCornerShape(18.dp))
            .border(1.dp, MabiColors.Line, RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) { content() }
}

@Composable
private fun PickupCard(state: HomeUiState, onDetailsChange: (String) -> Unit) = Card {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(12.dp).background(MabiColors.Success, CircleShape))
        Spacer(Modifier.width(8.dp))
        Text(
            stringResource(if (state.draft.pickupMovedByUser) R.string.home_pickup_pinned else R.string.home_pickup_current),
            style = MaterialTheme.typography.labelMedium,
            color = MabiColors.Slate,
        )
    }
    Text(
        text = state.pickupLabel ?: stringResource(if (state.draft.pickup == null) R.string.home_pickup_detecting else R.string.home_pickup_finding_name),
        style = MaterialTheme.typography.titleSmall,
        color = MabiColors.Navy,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
    Text(stringResource(R.string.home_pickup_drag_hint), style = MaterialTheme.typography.bodySmall, color = MabiColors.Slate)
    MabiTextField(
        value = state.draft.pickupDetails,
        onValueChange = onDetailsChange,
        label = stringResource(R.string.home_pickup_details),
        placeholder = stringResource(R.string.home_pickup_details_hint),
        leadingIcon = DsR.drawable.ic_mabi_place,
    )
}

@Composable
private fun DropOffCard(draft: BookingDraft, onChoose: () -> Unit, onClear: () -> Unit) {
    val dropOff = draft.dropOff
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .background(MabiColors.White, RoundedCornerShape(18.dp))
            .border(1.dp, MabiColors.Line, RoundedCornerShape(18.dp))
            .clickable(role = Role.Button, onClick = onChoose)
            .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(12.dp).background(MabiColors.Pink, CircleShape))
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.home_dropoff), style = MaterialTheme.typography.labelMedium, color = MabiColors.Slate)
            Text(
                text = when {
                    dropOff == null -> stringResource(R.string.home_dropoff_hint)
                    dropOff is DropOff.Pin && dropOff.label.isBlank() -> stringResource(R.string.home_dropoff_pin)
                    else -> dropOff.label
                },
                style = MaterialTheme.typography.titleSmall,
                color = if (dropOff == null) MabiColors.Slate else MabiColors.Navy,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (dropOff != null) {
            IconButton(onClick = onClear) { Icon(painterResource(DsR.drawable.ic_mabi_close), stringResource(R.string.home_dropoff_clear), tint = MabiColors.Slate) }
        } else {
            Icon(painterResource(DsR.drawable.ic_mabi_search), null, tint = MabiColors.Pink, modifier = Modifier.padding(12.dp))
        }
    }
}

@Composable
private fun VehiclePicker(selected: VehicleType, onChange: (VehicleType) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        VehicleType.entries.forEach { type ->
            val active = type == selected
            Column(
                Modifier
                    .weight(1f)
                    .heightIn(min = 56.dp)
                    .background(if (active) MabiColors.PinkTint else MabiColors.White, RoundedCornerShape(14.dp))
                    .border(BorderStroke(2.dp, if (active) MabiColors.Pink else MabiColors.Line), RoundedCornerShape(14.dp))
                    .clickable(role = Role.RadioButton) { onChange(type) }
                    .padding(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(stringResource(type.labelRes()), style = MaterialTheme.typography.titleSmall, color = if (active) MabiColors.Pink else MabiColors.Navy)
                Text(stringResource(type.descriptionRes()), style = MaterialTheme.typography.bodySmall, color = MabiColors.Slate)
            }
        }
    }
}

@Composable
private fun PassengerStepper(state: HomeUiState, onChange: (Int) -> Unit) = Card {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.home_passengers), style = MaterialTheme.typography.titleSmall, color = MabiColors.Navy)
            Text(
                stringResource(R.string.home_passengers_max, state.maxPassengers, stringResource(state.draft.vehicle.labelRes())),
                style = MaterialTheme.typography.bodySmall,
                color = MabiColors.Slate,
            )
        }
        OutlinedIconButton(onClick = { onChange(-1) }, enabled = state.draft.passengers > 1, modifier = Modifier.size(48.dp)) {
            Icon(painterResource(DsR.drawable.ic_mabi_remove), stringResource(R.string.home_passengers_less))
        }
        Text(
            "${state.draft.passengers}",
            style = MaterialTheme.typography.titleLarge,
            color = MabiColors.Navy,
            modifier = Modifier.padding(horizontal = 14.dp),
        )
        OutlinedIconButton(onClick = { onChange(1) }, enabled = state.draft.passengers < state.maxPassengers, modifier = Modifier.size(48.dp)) {
            Icon(painterResource(DsR.drawable.ic_mabi_add), stringResource(R.string.home_passengers_more))
        }
    }
    state.passengerError?.let { Text(it.asString(), style = MaterialTheme.typography.bodySmall, color = MabiColors.Danger) }
}

@Composable
private fun EstimateRow(state: HomeUiState) {
    val fare = state.fareRange
    if (fare == null && state.distanceKm == null) return
    Row(
        Modifier.fillMaxWidth().background(MabiColors.White, RoundedCornerShape(14.dp)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.home_fare_estimate), style = MaterialTheme.typography.labelMedium, color = MabiColors.Slate)
            Text(fare ?: stringResource(R.string.home_fare_unavailable), style = MaterialTheme.typography.titleMedium, color = MabiColors.Pink)
        }
        state.distanceKm?.let {
            Text(stringResource(R.string.home_distance_km, it), style = MaterialTheme.typography.bodyMedium, color = MabiColors.Navy)
        }
    }
}

fun VehicleType.labelRes() = when (this) {
    VehicleType.HabalHabal -> R.string.vehicle_habal_habal
    VehicleType.Pedicab -> R.string.vehicle_pedicab
}

private fun VehicleType.descriptionRes() = when (this) {
    VehicleType.HabalHabal -> R.string.vehicle_habal_habal_desc
    VehicleType.Pedicab -> R.string.vehicle_pedicab_desc
}

@Preview(widthDp = 360, heightDp = 780)
@Composable
private fun HomePreview() {
    MabiGoTheme {
        HomeScreen(
            state = HomeUiState(
                permission = LocationPermissionStatus.Precise,
                pickupLabel = "Poblacion, Mabinay",
                draft = BookingDraft(pickup = GeoPoint.MABINAY_CENTER, dropOff = null),
                nearbyDrivers = 4,
                guestName = "Juan Dela Cruz",
                guestPhone = "0917 123 4567",
            ),
            onRequestPermission = {}, onTurnOnGps = {}, onRetry = {}, onUseMyLocation = {}, onChooseDropOff = {}, onClearDropOff = {},
            onCancelChoosingOnMap = {}, onPickupDetailsChange = {}, onVehicleChange = {}, onPassengersChange = {}, onNoteChange = {},
            onBook = {}, onOpenHistory = {}, onOpenProfile = {}, onOpenAbout = {},
            map = { Box(it.background(MabiColors.Line)) },
        )
    }
}
