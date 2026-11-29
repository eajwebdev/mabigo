package ph.mabinay.mabigo.core.map.dev

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.maps.android.compose.CameraPositionState
import ph.mabinay.mabigo.core.designsystem.component.GpsOffBanner
import ph.mabinay.mabigo.core.designsystem.component.MabiButton
import ph.mabinay.mabigo.core.designsystem.theme.MabiColors
import ph.mabinay.mabigo.core.designsystem.theme.MabiGoTheme
import ph.mabinay.mabigo.core.location.LocationPermissionStatus
import ph.mabinay.mabigo.core.location.rememberGpsResolutionLauncher
import ph.mabinay.mabigo.core.location.rememberLocationPermissionRequester
import ph.mabinay.mabigo.core.map.DriverMarker
import ph.mabinay.mabigo.core.map.MabiGoMap
import ph.mabinay.mabigo.core.map.MabiGoMapDefaults
import ph.mabinay.mabigo.core.map.R
import ph.mabinay.mabigo.core.map.rememberMabiGoCameraState
import ph.mabinay.mabigo.core.map.toLatLng

@Composable
fun MapPreviewRoute(
    onBack: () -> Unit,
    viewModel: MapPreviewViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val permission = rememberLocationPermissionRequester(viewModel::onPermissionResult)
    val launchGps = rememberGpsResolutionLauncher(viewModel::onGpsResolutionResult)
    LaunchedEffect(Unit) { viewModel.gpsResolution.collect { launchGps(it) } }
    val camera = rememberMabiGoCameraState()

    // Centre on the first GPS fix.
    LaunchedEffect(state.user != null && state.followUserOnce) {
        val user = state.user
        if (user != null && state.followUserOnce) {
            camera.animate(CameraUpdateFactory.newLatLngZoom(user.point.toLatLng(), MabiGoMapDefaults.STREET_ZOOM - 1))
            viewModel.onCameraCentered()
        }
    }

    MapPreviewScreen(
        state = state,
        camera = camera,
        onBack = onBack,
        onRequestPermission = permission::request,
        onTurnOnGps = viewModel::onTurnOnGps,
        onPickupMoved = viewModel::onPickupMoved,
        onMapClick = viewModel::onMapClick,
    )
}

@Composable
fun MapPreviewScreen(
    state: MapPreviewUiState,
    onBack: () -> Unit,
    onRequestPermission: () -> Unit,
    onTurnOnGps: () -> Unit,
    onPickupMoved: (ph.mabinay.mabigo.core.model.GeoPoint) -> Unit,
    onMapClick: (ph.mabinay.mabigo.core.model.GeoPoint) -> Unit,
    modifier: Modifier = Modifier,
    camera: CameraPositionState = rememberMabiGoCameraState(),
) {
    val driver = state.testDriver?.let {
        DriverMarker(id = "test", position = it, bearing = state.testDriverBearing, title = stringResource(R.string.map_test_driver))
    }
    Box(modifier.fillMaxSize()) {
        MabiGoMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = camera,
            userLocation = state.user?.point,
            userAccuracyMeters = state.user?.accuracyMeters,
            pickup = state.pickup,
            onPickupMoved = onPickupMoved,
            dropOff = state.dropOff,
            route = state.route,
            drivers = listOfNotNull(driver),
            onMapClick = onMapClick,
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .safeDrawingPadding()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(MabiColors.White, RoundedCornerShape(14.dp))
                    .padding(start = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                    Text(stringResource(R.string.map_preview_title), style = MaterialTheme.typography.titleMedium, color = MabiColors.Navy)
                    Text(
                        text = state.user?.let {
                            stringResource(R.string.map_user_fix, it.point.latitude, it.point.longitude, it.accuracyMeters ?: 0f)
                        } ?: stringResource(R.string.map_waiting_fix),
                        style = MaterialTheme.typography.bodySmall,
                        color = MabiColors.Slate,
                    )
                }
                TextButton(onClick = onBack) { Text(stringResource(R.string.map_back)) }
            }
            if (!state.mapsKeyConfigured) {
                Text(
                    stringResource(R.string.map_key_missing),
                    style = MaterialTheme.typography.bodySmall,
                    color = MabiColors.White,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MabiColors.Danger, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                )
            }
            if (!state.gpsEnabled) GpsOffBanner(onTurnOn = onTurnOnGps)
        }
        if (state.permission == LocationPermissionStatus.Denied) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .safeDrawingPadding()
                    .padding(16.dp)
                    .background(MabiColors.White, RoundedCornerShape(18.dp))
                    .padding(16.dp),
            ) {
                Text(stringResource(R.string.map_permission_rationale), style = MaterialTheme.typography.bodyMedium, color = MabiColors.Navy)
                MabiButton(
                    text = stringResource(R.string.map_allow_location),
                    onClick = onRequestPermission,
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                )
            }
        } else {
            Text(
                stringResource(R.string.map_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MabiColors.White,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .safeDrawingPadding()
                    .padding(16.dp)
                    .background(MabiColors.Navy.copy(alpha = 0.85f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 640)
@Composable
private fun MapPreviewScreenPreview() {
    MabiGoTheme {
        MapPreviewScreen(
            state = MapPreviewUiState(permission = LocationPermissionStatus.Denied, gpsEnabled = false, mapsKeyConfigured = false),
            onBack = {}, onRequestPermission = {}, onTurnOnGps = {}, onPickupMoved = {}, onMapClick = {},
        )
    }
}
