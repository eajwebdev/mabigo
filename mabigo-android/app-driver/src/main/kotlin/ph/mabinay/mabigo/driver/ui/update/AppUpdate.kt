package ph.mabinay.mabigo.driver.ui.update

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ph.mabinay.mabigo.core.database.repository.LookupRepository
import ph.mabinay.mabigo.core.model.AppUpdateCheck
import ph.mabinay.mabigo.core.model.AppUpdateInfo
import ph.mabinay.mabigo.core.model.AppUpdateStatus
import ph.mabinay.mabigo.core.model.MabiGoEnvironment
import ph.mabinay.mabigo.core.network.AppUpdateGate
import ph.mabinay.mabigo.core.ui.AppUpdateHost
import javax.inject.Inject

/** Compares this build with the newest published APK (Admin > App Updates). */
@HiltViewModel
class AppUpdateViewModel @Inject constructor(
    private val lookups: LookupRepository,
    gate: AppUpdateGate,
    private val env: MabiGoEnvironment,
) : ViewModel() {
    /** versionCode of an optional update the user tapped "Later" on (asked again next launch). */
    private val skipped = MutableStateFlow<Int?>(null)

    val status: StateFlow<AppUpdateStatus> = combine(lookups.config, gate.forcedDownloadUrl, skipped) { config, forced, skip ->
        val status = AppUpdateCheck.status(
            info = config.appUpdates[env.app],
            currentVersionCode = env.versionCode,
            forcedDownloadUrl = forced,
            fallbackDownloadUrl = AppUpdateCheck.downloadPage(env.apiBaseUrl, env.app),
        )
        if (status is AppUpdateStatus.Available && status.info.latestVersionCode == skip) AppUpdateStatus.UpToDate else status
    }.stateIn(viewModelScope, SharingStarted.Eagerly, AppUpdateStatus.UpToDate)

    /** Every time the app comes to the front: a new release is noticed within seconds. */
    fun refresh() {
        viewModelScope.launch { lookups.refreshConfig() }
    }

    fun skip(info: AppUpdateInfo) {
        skipped.value = info.latestVersionCode
    }
}

@Composable
fun AppUpdateGateRoute(viewModel: AppUpdateViewModel = hiltViewModel(), content: @Composable () -> Unit) {
    val status by viewModel.status.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    AppUpdateHost(status, onDismissAvailable = viewModel::skip, content = content)
}
