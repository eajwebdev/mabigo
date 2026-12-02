package ph.mabinay.mabigo.ui.ride

import ph.mabinay.mabigo.core.ui.R as UiR
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ph.mabinay.mabigo.R
import ph.mabinay.mabigo.core.designsystem.R as DsR
import ph.mabinay.mabigo.core.designsystem.component.ErrorState
import ph.mabinay.mabigo.core.designsystem.component.GpsOffBanner
import ph.mabinay.mabigo.core.designsystem.component.MabiButton
import ph.mabinay.mabigo.core.designsystem.component.MabiButtonStyle
import ph.mabinay.mabigo.core.designsystem.theme.MabiColors
import ph.mabinay.mabigo.core.designsystem.theme.MabiGoTheme
import ph.mabinay.mabigo.core.map.DriverMarker
import ph.mabinay.mabigo.core.map.MabiGoMap
import ph.mabinay.mabigo.core.map.rememberMabiGoCamera
import ph.mabinay.mabigo.core.model.GeoPoint
import ph.mabinay.mabigo.core.model.RideStatus
import ph.mabinay.mabigo.core.network.model.DriverCardDto
import ph.mabinay.mabigo.core.network.model.RideDto
import ph.mabinay.mabigo.core.network.model.RidePointDto
import ph.mabinay.mabigo.core.ui.ConnectionChip
import ph.mabinay.mabigo.core.ui.AlertSounds
import ph.mabinay.mabigo.core.ui.OfflineBanner
import ph.mabinay.mabigo.core.ui.SosHoldButton
import ph.mabinay.mabigo.core.ui.SosScreen
import ph.mabinay.mabigo.core.ui.dial
import ph.mabinay.mabigo.core.ui.shareText
import ph.mabinay.mabigo.core.model.format.Peso

@Composable
fun RideRoute(
    onBookAgain: () -> Unit,
    onBack: () -> Unit,
    onTurnOnGps: () -> Unit,
    viewModel: RideViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val camera = rememberMabiGoCamera()
    LaunchedEffect(Unit) {
        viewModel.events.collect {
            when (it) {
                RideEvent.BookAgain -> onBookAgain()
                RideEvent.DriverFound -> AlertSounds.playOnce(context, R.raw.driver_found)
            }
        }
    }
    BackHandler(onBack = onBack)

    // Keep both the driver and where they are heading in view (pickup, then drop-off), so the
    // passenger can see how close the driver is. Before a driver is found: the pickup.
    val nextStop = if (state.stage == RideStage.OnTrip) state.ride?.dropoff?.point else state.ride?.pickup?.point
    val driver = state.driverPosition.takeIf { state.stage.isTracking }
    val focus = if (state.stage == RideStage.Completed) {
        listOfNotNull(state.ride?.pickup?.point, state.ride?.dropoff?.point) // the whole trip
    } else {
        listOfNotNull(driver, nextStop).ifEmpty { listOfNotNull(state.ride?.pickup?.point) }
    }
    LaunchedEffect(focus, camera.visibleAreaDp) {
        when (focus.size) {
            0 -> Unit
            1 -> camera.animateTo(focus.single(), durationMillis = 800)
            else -> camera.fit(focus, durationMillis = 800)
        }
    }

    val shareSubject = stringResource(R.string.ride_share_subject)
    val shareBody = state.ride?.shareUrl?.let { stringResource(R.string.ride_share_text, it) }

    RideScreen(
        state = state,
        onBack = onBack,
        onRetry = viewModel::retry,
        onTurnOnGps = onTurnOnGps,
        onCall = { state.driver?.phone?.let { dial(context, it) } },
        onShare = { shareBody?.let { shareText(context, shareSubject, it) } },
        onSos = viewModel::sendSos,
        onCancel = viewModel::askCancel,
        onRating = viewModel::onRatingChange,
        onComment = viewModel::onCommentChange,
        onSubmitRating = viewModel::submitRating,
        onBookAgain = viewModel::bookAgain,
        map = { modifier ->
            val ride = state.ride
            val target = when (state.stage) {
                RideStage.OnTrip -> ride?.dropoff?.point
                else -> ride?.pickup?.point
            }
            MabiGoMap(
                modifier = modifier,
                camera = camera,
                contentPadding = PaddingValues(top = 88.dp),
                pickup = ride?.pickup?.point?.takeIf { state.stage != RideStage.OnTrip },
                dropOff = ride?.dropoff?.point,
                route = if (state.stage.isTracking) listOfNotNull(state.driverPosition, target) else listOfNotNull(ride?.pickup?.point, ride?.dropoff?.point),
                drivers = if (state.stage.isTracking && state.driverPosition != null) {
                    listOf(DriverMarker(state.driver?.id?.toString() ?: "driver", state.driverPosition!!, state.driverBearing, state.driver?.name, state.lastLocationAtMillis))
                } else {
                    emptyList()
                },
            )
        },
    )

    if (state.showCancelDialog) CancelRideDialog(onConfirm = viewModel::cancel, onDismiss = viewModel::dismissCancel)
    SosScreen(state.sos, hotline = state.lguHotline, emergencyNumber = state.emergencyNumber, onClose = viewModel::closeSos)
}

@Composable
fun RideScreen(
    state: RideUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onTurnOnGps: () -> Unit,
    onCall: () -> Unit,
    onShare: () -> Unit,
    onSos: () -> Unit,
    onCancel: () -> Unit,
    onRating: (Int) -> Unit,
    onComment: (String) -> Unit,
    onSubmitRating: () -> Unit,
    onBookAgain: () -> Unit,
    map: @Composable (Modifier) -> Unit,
) {
    // Driver card, call, share and SOS must fit without scrolling; the rating form needs even more room.
    val mapWeight = when (state.stage) {
        RideStage.Searching, RideStage.Loading -> 0.55f
        RideStage.Completed -> 0.3f
        else -> 0.42f
    }
    Column(Modifier.fillMaxSize().background(MabiColors.Background)) {
        Box(Modifier.fillMaxWidth().weight(mapWeight)) {
            map(Modifier.fillMaxSize())
            if (state.stage == RideStage.Searching) RadarPulse(Modifier.align(Alignment.Center).padding(top = 88.dp))
            Column(Modifier.fillMaxWidth().statusBarsPadding().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    Modifier.fillMaxWidth().background(MabiColors.Navy, RoundedCornerShape(16.dp)).padding(end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(DsR.drawable.ic_mabi_arrow_back), stringResource(UiR.string.action_back), tint = MabiColors.White)
                    }
                    Text(
                        state.ride?.code?.let { stringResource(R.string.ride_code, it) } ?: stringResource(R.string.ride_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MabiColors.White,
                        modifier = Modifier.weight(1f),
                    )
                    if (state.stage.isTracking || state.stage == RideStage.Searching) {
                        ConnectionChip(state.connection)
                    }
                }
                OfflineBanner(state.isOnline, onRetry)
                if (!state.gpsEnabled && state.stage.isTracking) GpsOffBanner(onTurnOn = onTurnOnGps)
                if (state.isStale) {
                    Text(
                        stringResource(R.string.ride_last_updated, state.secondsSinceUpdate ?: 0),
                        style = MaterialTheme.typography.labelLarge,
                        color = MabiColors.White,
                        modifier = Modifier.background(MabiColors.Amber, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f - mapWeight)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            state.actionMessage?.let {
                Text(
                    it.asString(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MabiColors.Navy,
                    modifier = Modifier.fillMaxWidth().background(MabiColors.AmberTint, RoundedCornerShape(12.dp)).padding(12.dp),
                )
            }
            if (state.stage.isTracking || state.stage == RideStage.Completed) RideProgress(state.stage)
            when (state.stage) {
                RideStage.Loading -> if (state.loadError != null) {
                    ErrorState(onRetry = onRetry, message = state.loadError.asString())
                } else {
                    CircularProgressIndicator(color = MabiColors.Pink, modifier = Modifier.align(Alignment.CenterHorizontally))
                }
                RideStage.Searching -> SearchingPanel(state, onCancel)
                RideStage.DriverComing, RideStage.DriverArrived -> TrackingPanel(state, onCall, onShare, onSos, onCancel)
                RideStage.OnTrip -> OnTripPanel(state, onCall, onShare, onSos)
                RideStage.Completed -> CompletedPanel(state, onRating, onComment, onSubmitRating, onBookAgain)
                RideStage.Cancelled, RideStage.Expired, RideStage.NoShow -> EndedPanel(state, onBookAgain)
            }
        }
    }
}

@Composable
private fun Headline(title: String, subtitle: String?) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = MaterialTheme.typography.headlineSmall, color = MabiColors.Navy, textAlign = TextAlign.Center)
        subtitle?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MabiColors.Slate, textAlign = TextAlign.Center) }
    }
}

@Composable
private fun TripSummary(ride: RideDto?) {
    ride ?: return
    Column(
        Modifier.fillMaxWidth().background(MabiColors.White, RoundedCornerShape(14.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Dot(MabiColors.Success)
            Text(
                "  " + (ride.pickup.address ?: stringResource(R.string.ride_pickup)) + (ride.pickup.details?.let { " · $it" } ?: ""),
                style = MaterialTheme.typography.bodySmall,
                color = MabiColors.Ink,
                maxLines = 2,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Dot(MabiColors.Pink)
            Text("  " + (ride.dropoff.label ?: ride.dropoff.details ?: stringResource(R.string.ride_dropoff)), style = MaterialTheme.typography.bodySmall, color = MabiColors.Ink, maxLines = 2)
        }
        ride.fareEstimate?.let {
            Text(stringResource(R.string.ride_fare_cash, Peso.format(it)), style = MaterialTheme.typography.labelLarge, color = MabiColors.Pink)
        }
    }
}

@Composable
private fun SearchingPanel(state: RideUiState, onCancel: () -> Unit) {
    Headline(stringResource(R.string.searching_title), stringResource(R.string.searching_subtitle))
    TripSummary(state.ride)
    MabiButton(stringResource(R.string.searching_cancel), onClick = onCancel, style = MabiButtonStyle.Ghost, loading = state.cancelling, modifier = Modifier.fillMaxWidth())
}

/**
 * Call / Share trip / SOS. Only shown while the ride is active (accepted -> on trip): the /t/{token}
 * share link stops working when the ride ends, so Share is not offered on the ended screens.
 */
@Composable
private fun ActionRow(onCall: () -> Unit, onShare: () -> Unit, onSos: () -> Unit, canCall: Boolean, canShare: Boolean) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MabiButton(stringResource(R.string.ride_call), onClick = onCall, enabled = canCall, style = MabiButtonStyle.Dark, leadingIcon = DsR.drawable.ic_mabi_call, modifier = Modifier.weight(1f))
        MabiButton(stringResource(R.string.ride_share), onClick = onShare, enabled = canShare, style = MabiButtonStyle.Ghost, leadingIcon = DsR.drawable.ic_mabi_share, modifier = Modifier.weight(1f))
    }
    SosHoldButton(onActivated = onSos, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun TrackingPanel(state: RideUiState, onCall: () -> Unit, onShare: () -> Unit, onSos: () -> Unit, onCancel: () -> Unit) {
    val arrived = state.stage == RideStage.DriverArrived
    Headline(
        stringResource(if (arrived) R.string.tracking_arrived_title else R.string.tracking_title),
        when {
            arrived -> stringResource(R.string.tracking_arrived_body)
            state.etaMinutes != null -> stringResource(R.string.tracking_eta, state.etaMinutes!!)
            else -> stringResource(R.string.tracking_on_the_way)
        },
    )
    // Pickup verification (prompt 10): big photo and plate while the driver comes / waits.
    state.driver?.let { DriverCard(it, large = true) }
    Text(stringResource(R.string.tracking_check_plate), style = MaterialTheme.typography.bodyMedium, color = MabiColors.Navy)
    ActionRow(onCall, onShare, onSos, canCall = state.driver?.phone != null, canShare = state.canShare)
    MabiButton(stringResource(R.string.ride_cancel), onClick = onCancel, style = MabiButtonStyle.Ghost, loading = state.cancelling, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun OnTripPanel(state: RideUiState, onCall: () -> Unit, onShare: () -> Unit, onSos: () -> Unit) {
    Headline(
        stringResource(R.string.ontrip_title),
        state.etaMinutes?.let { stringResource(R.string.ontrip_eta, it) } ?: state.ride?.dropoff?.label?.let { stringResource(R.string.ontrip_to, it) },
    )
    state.driver?.let { DriverCard(it) }
    TripSummary(state.ride)
    ActionRow(onCall, onShare, onSos, canCall = state.driver?.phone != null, canShare = state.canShare)
}

@Composable
private fun CompletedPanel(state: RideUiState, onRating: (Int) -> Unit, onComment: (String) -> Unit, onSubmit: () -> Unit, onBookAgain: () -> Unit) {
    Headline(stringResource(R.string.completed_title), stringResource(R.string.completed_subtitle))
    state.ride?.fareEstimate?.let {
        Text(
            stringResource(R.string.completed_pay_cash, Peso.format(it)),
            style = MaterialTheme.typography.titleLarge,
            color = MabiColors.Pink,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().background(MabiColors.PinkTint, RoundedCornerShape(14.dp)).padding(12.dp),
        )
    }
    state.driver?.let { DriverCard(it) }
    if (state.rated) {
        Text(stringResource(R.string.rate_thanks), style = MaterialTheme.typography.titleMedium, color = MabiColors.SuccessText, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    } else {
        RatingPanel(state.ratingScore, state.ratingComment, state.ratingSubmitting, onRating, onComment, onSubmit)
    }
    MabiButton(stringResource(R.string.book_again), onClick = onBookAgain, style = MabiButtonStyle.Dark, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun EndedPanel(state: RideUiState, onBookAgain: () -> Unit) {
    val (title, body) = when (state.stage) {
        RideStage.Expired -> R.string.ended_expired_title to R.string.ended_expired_body
        RideStage.NoShow -> R.string.ended_no_show_title to R.string.ended_no_show_body
        else -> if (state.cancelledBy == "driver") R.string.ended_driver_cancelled_title to R.string.ended_driver_cancelled_body
        else R.string.ended_cancelled_title to R.string.ended_cancelled_body
    }
    Headline(stringResource(title), stringResource(body))
    MabiButton(stringResource(R.string.book_again), onClick = onBookAgain, modifier = Modifier.fillMaxWidth())
}

// ------------------------------------------------------------------ previews

internal fun sampleRide(status: RideStatus) = RideDto(
    id = 7, code = "MG-7K2P", status = status, pickup = RidePointDto(9.7296, 122.9237, address = "Poblacion, Mabinay", details = "Near the plaza"),
    dropoff = RidePointDto(9.74, 122.93, label = "Mabinay Public Market"), fareEstimate = 45.0, etaMinutes = 4,
    driver = sampleDriver(), shareUrl = "https://mabigo.example/t/abc",
)

internal fun sampleDriver() = DriverCardDto(
    id = 3, name = "Pedro Santos", phone = "+639171234567", plate = "ABC 1234", vehicleMake = "Honda TMX", vehicleColor = "Red",
    ratingAvg = 4.8, ratingCount = 52, lguVerified = true,
)

@Preview(widthDp = 360, heightDp = 760)
@Composable
private fun RideTrackingPreview() {
    MabiGoTheme {
        RideScreen(
            state = RideUiState(rideId = 7, ride = sampleRide(RideStatus.Accepted), status = RideStatus.Accepted, driver = sampleDriver(), driverPosition = GeoPoint(9.73, 122.92), isLive = true),
            onBack = {}, onRetry = {}, onTurnOnGps = {}, onCall = {}, onShare = {}, onSos = {}, onCancel = {}, onRating = {}, onComment = {}, onSubmitRating = {}, onBookAgain = {},
            map = { Box(it.background(MabiColors.Line)) },
        )
    }
}
