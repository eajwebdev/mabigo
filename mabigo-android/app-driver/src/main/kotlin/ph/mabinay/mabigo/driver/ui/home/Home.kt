package ph.mabinay.mabigo.driver.ui.home

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ph.mabinay.mabigo.core.designsystem.R as DsR
import ph.mabinay.mabigo.core.designsystem.brand.MabiGoLogoHorizontal
import ph.mabinay.mabigo.core.designsystem.component.GpsOffBanner
import ph.mabinay.mabigo.core.designsystem.component.LightStatusBarIcons
import ph.mabinay.mabigo.core.designsystem.component.StatusChip
import ph.mabinay.mabigo.core.designsystem.component.StatusTone
import ph.mabinay.mabigo.core.designsystem.eaj.PoweredByEAJ
import ph.mabinay.mabigo.core.designsystem.theme.MabiColors
import ph.mabinay.mabigo.core.designsystem.theme.MabiGoTheme
import ph.mabinay.mabigo.core.location.LocationPermissions
import ph.mabinay.mabigo.core.location.rememberGpsResolutionLauncher
import ph.mabinay.mabigo.core.location.rememberLocationPermissionRequester
import ph.mabinay.mabigo.core.model.format.Peso
import ph.mabinay.mabigo.core.ui.ConnectionChip
import ph.mabinay.mabigo.core.ui.OfflineBanner
import ph.mabinay.mabigo.core.ui.PersonAvatar
import ph.mabinay.mabigo.driver.R
import ph.mabinay.mabigo.driver.data.StatsDto
import ph.mabinay.mabigo.driver.domain.GateDestination
import ph.mabinay.mabigo.driver.domain.LicenseBanner
import ph.mabinay.mabigo.driver.tracking.DriverLocationService

@Composable
fun HomeRoute(
    onGate: (GateDestination) -> Unit,
    onOpenTrip: (Long) -> Unit,
    onOpenProfile: () -> Unit,
    onOpenAbout: () -> Unit,
    onBatteryGuide: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val permission = rememberLocationPermissionRequester { status -> viewModel.onPermission(status) }
    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { viewModel.onNotificationsAnswered() }
    val background = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { viewModel.onBackgroundAnswered() }
    val gps = rememberGpsResolutionLauncher { viewModel.onGpsResult(it) }
    var explainBackground by remember { mutableStateOf(false) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }
    LaunchedEffect(Unit) {
        viewModel.events.collect { e ->
            when (e) {
                HomeEvent.RequestLocationPermission -> permission.request()
                HomeEvent.RequestNotificationPermission -> LocationPermissions.notificationPermissionOrNull()?.let { notifications.launch(it) } ?: viewModel.onNotificationsAnswered()
                is HomeEvent.ResolveGps -> gps(e.request)
                // Started only here, on a visible screen: "Go Online" was tapped, or a ride is still running.
                HomeEvent.StartService -> DriverLocationService.start(context)
                HomeEvent.StopService -> DriverLocationService.goOffline(context)
                HomeEvent.ShowBatteryGuide -> onBatteryGuide()
                is HomeEvent.Gate -> onGate(e.destination)
                is HomeEvent.OpenTrip -> onOpenTrip(e.rideId)
            }
        }
    }
    HomeScreen(state, viewModel::toggleOnline, viewModel::refresh, viewModel::onTurnOnGps, { explainBackground = true }, onOpenProfile, onOpenAbout)
    if (explainBackground) {
        AlertDialog(
            onDismissRequest = { explainBackground = false },
            title = { Text(stringResource(R.string.bg_location_title)) },
            text = { Text(stringResource(R.string.bg_location_body)) },
            confirmButton = {
                TextButton(onClick = {
                    explainBackground = false
                    LocationPermissions.backgroundPermissionOrNull()?.let { background.launch(it) }
                }) { Text(stringResource(R.string.bg_location_allow)) }
            },
            dismissButton = { TextButton(onClick = { explainBackground = false; viewModel.onBackgroundAnswered() }) { Text(stringResource(R.string.bg_location_later)) } },
        )
    }
}

@Composable
fun HomeScreen(
    state: HomeUiState,
    onToggleOnline: () -> Unit,
    onRetry: () -> Unit,
    onTurnOnGps: () -> Unit,
    onExplainBackground: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    val self = state.self
    Column(Modifier.fillMaxSize().background(MabiColors.Background)) {
        LightStatusBarIcons()
        Row(Modifier.fillMaxWidth().background(MabiColors.Navy).statusBarsPadding().padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            MabiGoLogoHorizontal(onDark = true, modifier = Modifier.width(120.dp))
            Spacer(Modifier.width(6.dp))
            StatusChip(stringResource(R.string.driver_badge), StatusTone.Brand, showDot = false)
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onOpenProfile) { Icon(painterResource(DsR.drawable.ic_mabi_person), stringResource(R.string.profile_title), tint = MabiColors.White) }
            IconButton(onClick = onOpenAbout) { Icon(painterResource(DsR.drawable.ic_mabi_info), stringResource(R.string.about_title), tint = MabiColors.White) }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OfflineBanner(state.isOnline, onRetry)
            if (!state.gpsEnabled) GpsOffBanner(onTurnOn = onTurnOnGps)
            when (state.licenseBanner) {
                LicenseBanner.Warning30, LicenseBanner.Urgent7 -> Banner(
                    stringResource(R.string.license_banner, state.licenseDaysLeft ?: 0),
                    if (state.licenseBanner == LicenseBanner.Urgent7) StatusTone.Danger else StatusTone.Warning,
                )
                else -> Unit
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                PersonAvatar(self?.photoUrl, self?.profile?.fullName, size = 48.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(self?.profile?.fullName ?: "", style = MaterialTheme.typography.titleMedium, color = MabiColors.Navy)
                    Text(listOfNotNull(self?.vehicle?.plateNo, self?.vehicle?.bodyNo).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MabiColors.Slate)
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    StatusChip(stringResource(if (state.online) R.string.home_online else R.string.home_offline), if (state.online) StatusTone.Success else StatusTone.Neutral)
                    // Offers: live over Reverb, else polled every 5 s (prompt 09 fallback ladder).
                    if (state.online) ConnectionChip(state.connection)
                }
            }
            OnlineSwitch(state, onToggleOnline)
            Text(
                stringResource(if (state.online) R.string.home_online_hint else R.string.home_offline_hint),
                style = MaterialTheme.typography.bodySmall, color = MabiColors.Slate, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
            state.message?.let { Banner(it.asString(), StatusTone.Danger) }
            StatsRow(state.stats)
            if (state.showBackgroundLocationCard) {
                Column(Modifier.fillMaxWidth().background(MabiColors.White, RoundedCornerShape(14.dp)).clickable(onClick = onExplainBackground).padding(14.dp)) {
                    Text(stringResource(R.string.bg_location_card_title), style = MaterialTheme.typography.titleSmall, color = MabiColors.Navy)
                    Text(stringResource(R.string.bg_location_card_body), style = MaterialTheme.typography.bodySmall, color = MabiColors.Slate)
                }
            }
            if (state.online && state.queued > 0) {
                Text(stringResource(R.string.home_queued, state.queued), style = MaterialTheme.typography.bodySmall, color = MabiColors.Slate)
            }
        }
        Box(Modifier.navigationBarsPadding()) { PoweredByEAJ() }
    }
}

/** Big Go Online / Go Offline toggle (>= 120 dp, readable in sunlight). */
@Composable
private fun OnlineSwitch(state: HomeUiState, onToggle: () -> Unit) {
    val online = state.online
    Box(
        Modifier.fillMaxWidth().height(132.dp)
            .background(if (online) MabiColors.Success else MabiColors.Navy, RoundedCornerShape(28.dp))
            .clickable(role = Role.Switch, enabled = !state.switching, onClick = onToggle),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(18.dp).background(if (online) MabiColors.White else MabiColors.Disabled, CircleShape))
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(when { state.switching -> R.string.home_switching; online -> R.string.home_go_offline; else -> R.string.home_go_online }),
                style = MaterialTheme.typography.headlineMedium, color = MabiColors.White,
            )
        }
    }
}

@Composable
private fun StatsRow(stats: StatsDto?) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Stat(stringResource(R.string.stat_trips_today), "${stats?.tripsToday ?: 0}", Modifier.weight(1f))
        Stat(stringResource(R.string.stat_fares_today), Peso.format(stats?.faresToday ?: 0.0), Modifier.weight(1f))
        Stat(stringResource(R.string.stat_rating), if ((stats?.ratingCount ?: 0) > 0) "%.1f".format(stats!!.ratingAvg) else "–", Modifier.weight(1f))
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier) {
    Column(modifier.background(MabiColors.White, RoundedCornerShape(14.dp)).padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = MabiColors.Navy)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MabiColors.Slate)
    }
}

@Composable
private fun Banner(text: String, tone: StatusTone) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = tone.content, modifier = Modifier.fillMaxWidth().background(tone.container, RoundedCornerShape(12.dp)).padding(12.dp))
}

@Preview(widthDp = 360, heightDp = 760)
@Composable
private fun HomePreview() {
    MabiGoTheme { HomeScreen(HomeUiState(online = true, stats = StatsDto(3, 135.0, ratingAvg = 4.8, ratingCount = 12), licenseBanner = LicenseBanner.Warning30, licenseDaysLeft = 21), {}, {}, {}, {}, {}, {}) }
}
