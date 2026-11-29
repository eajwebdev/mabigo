package ph.mabinay.mabigo.driver.ui.profile

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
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
import ph.mabinay.mabigo.core.ui.AutoOfflineBanner
import ph.mabinay.mabigo.core.datastore.SettingsStore
import ph.mabinay.mabigo.core.designsystem.brand.MabiGoLogoStacked
import ph.mabinay.mabigo.core.designsystem.component.MabiButton
import ph.mabinay.mabigo.core.designsystem.component.MabiButtonStyle
import ph.mabinay.mabigo.core.designsystem.component.StatusChip
import ph.mabinay.mabigo.core.designsystem.eaj.EajAboutCard
import ph.mabinay.mabigo.core.database.repository.LookupRepository
import ph.mabinay.mabigo.core.model.MabiGoEnvironment
import ph.mabinay.mabigo.core.ui.LegalLinks
import ph.mabinay.mabigo.core.ui.LegalUrls
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import ph.mabinay.mabigo.core.designsystem.eaj.PoweredByEAJ
import ph.mabinay.mabigo.core.designsystem.theme.MabiColors
import ph.mabinay.mabigo.core.designsystem.theme.MabiGoTheme
import ph.mabinay.mabigo.core.model.DriverStatus
import ph.mabinay.mabigo.core.model.format.PhPhone
import ph.mabinay.mabigo.core.ui.PersonAvatar
import ph.mabinay.mabigo.core.ui.ScreenHeader
import ph.mabinay.mabigo.driver.BuildConfig
import ph.mabinay.mabigo.driver.R
import ph.mabinay.mabigo.driver.data.DriverAccount
import ph.mabinay.mabigo.driver.data.DriverSelfDto
import ph.mabinay.mabigo.driver.domain.WizardStep
import ph.mabinay.mabigo.driver.tracking.DriverLocationService
import ph.mabinay.mabigo.driver.tracking.TrackingStateStore
import ph.mabinay.mabigo.driver.ui.common.documentLabelRes
import ph.mabinay.mabigo.driver.ui.common.documentStatusRes
import ph.mabinay.mabigo.driver.ui.common.documentTone
import javax.inject.Inject

data class ProfileUiState(val self: DriverSelfDto? = null, val loggedOut: Boolean = false)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val account: DriverAccount,
    private val tracking: TrackingStateStore,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ProfileUiState(account.self.value))
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch { account.refresh() }
        viewModelScope.launch { account.self.collect { s -> _uiState.update { it.copy(self = s) } } }
    }

    val isTracking: Boolean get() = tracking.state.value.running

    fun logout() {
        viewModelScope.launch {
            account.logout()
            _uiState.update { it.copy(loggedOut = true) }
        }
    }
}

/** Profile (prompt 08 screen 8): documents read-only after approval; sensitive edits warn first. */
@Composable
fun ProfileRoute(onBack: () -> Unit, onEdit: (WizardStep) -> Unit, onLoggedOut: () -> Unit, onAbout: () -> Unit, viewModel: ProfileViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var warn by remember { mutableStateOf<WizardStep?>(null) }
    LaunchedEffect(state.loggedOut) { if (state.loggedOut) onLoggedOut() }
    val approved = state.self?.status == DriverStatus.Approved
    ProfileScreen(
        state = state,
        onBack = onBack,
        onEdit = { step -> if (approved && (step == WizardStep.Vehicle || step == WizardStep.License)) warn = step else onEdit(step) },
        onLogout = {
            if (viewModel.isTracking) DriverLocationService.goOffline(context)
            viewModel.logout()
        },
        onAbout = onAbout,
    )
    warn?.let { step ->
        AlertDialog(
            onDismissRequest = { warn = null },
            title = { Text(stringResource(R.string.wizard_sensitive_title)) },
            text = { Text(stringResource(R.string.wizard_sensitive_body)) },
            confirmButton = { TextButton(onClick = { warn = null; onEdit(step) }) { Text(stringResource(R.string.profile_edit_anyway), color = MabiColors.Danger) } },
            dismissButton = { TextButton(onClick = { warn = null }) { Text(stringResource(ph.mabinay.mabigo.core.ui.R.string.action_cancel)) } },
        )
    }
}

@Composable
fun ProfileScreen(state: ProfileUiState, onBack: () -> Unit, onEdit: (WizardStep) -> Unit, onLogout: () -> Unit, onAbout: () -> Unit) {
    val s = state.self
    Column(Modifier.fillMaxSize().background(MabiColors.Background)) {
        ScreenHeader(stringResource(R.string.profile_title), onBack)
        AutoOfflineBanner(modifier = Modifier.padding(horizontal = 16.dp))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (s == null) return@Column
            Row(verticalAlignment = Alignment.CenterVertically) {
                PersonAvatar(s.photoUrl, s.profile.fullName, size = 64.dp)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(s.profile.fullName.orEmpty(), style = MaterialTheme.typography.titleLarge, color = MabiColors.Navy)
                    Text(PhPhone.display(s.phone), style = MaterialTheme.typography.bodyMedium, color = MabiColors.Slate)
                    Text(s.statusLabel ?: s.status.name, style = MaterialTheme.typography.labelLarge, color = MabiColors.Pink)
                }
            }
            Section(stringResource(R.string.step_personal), listOf(s.profile.birthdate, s.profile.barangay, s.profile.address, s.profile.emergencyContactName?.let { "$it · ${PhPhone.display(s.profile.emergencyContactPhone)}" })) { onEdit(WizardStep.Personal) }
            Section(stringResource(R.string.step_vehicle), listOf(s.vehicle.type?.let { stringResource(if (it == ph.mabinay.mabigo.core.model.VehicleType.HabalHabal) R.string.vehicle_habal_habal else R.string.vehicle_pedicab) }, s.vehicle.plateNo, s.vehicle.bodyNo, listOfNotNull(s.vehicle.make, s.vehicle.color).joinToString(" "))) { onEdit(WizardStep.Vehicle) }
            Section(stringResource(R.string.step_license), listOf(s.license.licenseNo, s.license.expiresAt?.let { stringResource(R.string.profile_license_expires, it) }, s.license.restrictionCodes)) { onEdit(WizardStep.License) }
            Text(stringResource(R.string.step_photos), style = MaterialTheme.typography.titleSmall, color = MabiColors.Navy)
            s.requiredDocuments.forEach { type ->
                val doc = s.document(type)
                Row(Modifier.fillMaxWidth().background(MabiColors.White, RoundedCornerShape(12.dp)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(documentLabelRes(type)), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    StatusChip(stringResource(documentStatusRes(doc?.status)), documentTone(doc?.status))
                }
            }
            if (s.status == DriverStatus.Approved) Text(stringResource(R.string.profile_documents_locked), style = MaterialTheme.typography.bodySmall, color = MabiColors.Slate)
            MabiButton(stringResource(R.string.about_title), onClick = onAbout, style = MabiButtonStyle.Ghost, modifier = Modifier.fillMaxWidth())
            MabiButton(stringResource(R.string.action_logout), onClick = onLogout, style = MabiButtonStyle.Dark, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun Section(title: String, lines: List<String?>, onEdit: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(MabiColors.White, RoundedCornerShape(14.dp)).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MabiColors.Navy, modifier = Modifier.weight(1f))
            TextButton(onClick = onEdit) { Text(stringResource(R.string.wizard_edit)) }
        }
        lines.filterNotNull().filter { it.isNotBlank() }.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = MabiColors.Ink) }
    }
}

/** About: version, EAJ credit, Privacy policy + Terms (prompt 10). */
@HiltViewModel
class AboutViewModel @Inject constructor(private val lookups: LookupRepository, env: MabiGoEnvironment) : ViewModel() {
    private val base = env.apiBaseUrl
    val links: StateFlow<Pair<String, String>> = lookups.config
        .map { LegalUrls.privacy(it.privacyUrl, base) to LegalUrls.terms(it.termsUrl, base) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, LegalUrls.privacy(null, base) to LegalUrls.terms(null, base))

    init {
        viewModelScope.launch { lookups.refreshConfig() }
    }
}

@Composable
fun AboutRoute(onBack: () -> Unit, viewModel: AboutViewModel = hiltViewModel()) {
    val links by viewModel.links.collectAsStateWithLifecycle()
    AboutScreen(onBack, links.first, links.second)
}

@Composable
fun AboutScreen(onBack: () -> Unit, privacyUrl: String? = null, termsUrl: String? = null) {
    Column(Modifier.fillMaxSize().background(MabiColors.Background)) {
        ScreenHeader(stringResource(R.string.about_title), onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            MabiGoLogoStacked(Modifier.width(170.dp))
            Text(stringResource(R.string.about_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE), style = MaterialTheme.typography.labelMedium, color = MabiColors.Slate)
            Text(stringResource(R.string.about_body), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            EajAboutCard()
            if (privacyUrl != null && termsUrl != null) LegalLinks(privacyUrl, termsUrl)
        }
        Box(Modifier.navigationBarsPadding()) { PoweredByEAJ() }
    }
}

/** One-time guide: brand-specific battery savers kill tracking (prompt 08 tracking step 6). */
@HiltViewModel
class BatteryGuideViewModel @Inject constructor(private val settings: SettingsStore) : ViewModel() {
    fun markShown() = viewModelScope.launch { settings.setBatteryGuideShown(true) }
}

object BatterySettings {
    val brand: String get() = Build.MANUFACTURER.lowercase()

    fun tipRes(): Int = when {
        "oppo" in brand || "realme" in brand -> R.string.battery_tip_oppo
        "vivo" in brand -> R.string.battery_tip_vivo
        "xiaomi" in brand || "redmi" in brand || "poco" in brand -> R.string.battery_tip_xiaomi
        "samsung" in brand -> R.string.battery_tip_samsung
        else -> R.string.battery_tip_generic
    }

    /** Brand auto-start page if it exists, else Android's battery optimisation list, else app details. */
    fun open(context: Context) {
        val candidates = buildList {
            if ("xiaomi" in brand || "redmi" in brand || "poco" in brand) add(Intent().setComponent(ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")))
            if ("oppo" in brand || "realme" in brand) add(Intent().setComponent(ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity")))
            if ("vivo" in brand) add(Intent().setComponent(ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity")))
            add(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}")))
            add(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
        }
        for (intent in candidates) {
            if (runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return
        }
    }
}

@Composable
fun BatteryGuideRoute(onDone: () -> Unit, viewModel: BatteryGuideViewModel = hiltViewModel()) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { viewModel.markShown() }
    Column(Modifier.fillMaxSize().background(MabiColors.Background)) {
        ScreenHeader(stringResource(R.string.battery_title), onDone)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.battery_body), style = MaterialTheme.typography.bodyLarge, color = MabiColors.Ink)
            Text(stringResource(BatterySettings.tipRes()), style = MaterialTheme.typography.bodyMedium, color = MabiColors.Navy,
                modifier = Modifier.fillMaxWidth().background(MabiColors.White, RoundedCornerShape(14.dp)).padding(14.dp))
            MabiButton(stringResource(R.string.battery_open_settings), onClick = { BatterySettings.open(context) }, modifier = Modifier.fillMaxWidth())
            MabiButton(stringResource(R.string.battery_done), onClick = onDone, style = MabiButtonStyle.Ghost, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun AboutPreview() {
    MabiGoTheme { AboutScreen(onBack = {}, privacyUrl = "https://example.org/privacy", termsUrl = "https://example.org/terms") }
}
