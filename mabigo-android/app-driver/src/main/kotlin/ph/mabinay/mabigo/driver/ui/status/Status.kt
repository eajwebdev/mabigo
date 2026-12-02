package ph.mabinay.mabigo.driver.ui.status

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ph.mabinay.mabigo.core.designsystem.brand.MabiGoLogoHorizontal
import ph.mabinay.mabigo.core.designsystem.component.LightStatusBarIcons
import ph.mabinay.mabigo.core.designsystem.component.MabiButton
import ph.mabinay.mabigo.core.designsystem.component.MabiButtonStyle
import ph.mabinay.mabigo.core.designsystem.component.StatusChip
import ph.mabinay.mabigo.core.designsystem.component.StatusTone
import ph.mabinay.mabigo.core.designsystem.eaj.PoweredByEAJ
import ph.mabinay.mabigo.core.designsystem.theme.MabiColors
import ph.mabinay.mabigo.core.designsystem.theme.MabiGoTheme
import ph.mabinay.mabigo.core.model.DriverStatus
import ph.mabinay.mabigo.core.network.ApiResult
import ph.mabinay.mabigo.core.network.NetworkMonitor
import ph.mabinay.mabigo.core.ui.OfflineBanner
import ph.mabinay.mabigo.core.ui.UiText
import ph.mabinay.mabigo.core.ui.toUiText
import ph.mabinay.mabigo.driver.R
import ph.mabinay.mabigo.driver.data.DocumentDto
import ph.mabinay.mabigo.driver.data.DriverAccount
import ph.mabinay.mabigo.driver.data.DriverEvent
import ph.mabinay.mabigo.driver.data.DriverEventSource
import ph.mabinay.mabigo.driver.data.DriverSelfDto
import ph.mabinay.mabigo.driver.domain.ApprovalGate
import ph.mabinay.mabigo.driver.domain.GateDestination
import ph.mabinay.mabigo.driver.ui.common.DocType
import ph.mabinay.mabigo.driver.ui.common.documentLabelRes
import javax.inject.Inject

data class StatusUiState(
    val self: DriverSelfDto? = null,
    val refreshing: Boolean = true,
    val submitting: Boolean = false,
    val message: UiText? = null,
    val isOnline: Boolean = true,
    val destination: GateDestination? = null,
)

/**
 * Waiting for approval / rejected / resubmit / suspended (prompt 08 screens 3 and 7).
 * Refreshes on pull, on resume, on DriverStatusChanged (Reverb) and when a push arrives.
 */
@HiltViewModel
class StatusViewModel @Inject constructor(
    private val account: DriverAccount,
    private val events: DriverEventSource,
    networkMonitor: NetworkMonitor,
) : ViewModel() {
    private val _uiState = MutableStateFlow(StatusUiState(self = account.self.value))
    val uiState: StateFlow<StatusUiState> = _uiState.asStateFlow()
    private var listening: Job? = null

    init {
        viewModelScope.launch { networkMonitor.isOnline.collect { on -> _uiState.update { it.copy(isOnline = on) } } }
        viewModelScope.launch { account.self.collect { s -> if (s != null) _uiState.update { it.copy(self = s) } } }
        refresh()
    }

    fun refresh() {
        _uiState.update { it.copy(refreshing = true) }
        viewModelScope.launch {
            when (val r = account.refresh()) {
                is ApiResult.Success -> {
                    val dest = ApprovalGate.destination(true, r.data)
                    _uiState.update { it.copy(refreshing = false, self = r.data, message = null, destination = dest.takeIf { d -> d == GateDestination.Home || d == GateDestination.Registration }) }
                    listen(r.data.id)
                }
                is ApiResult.Failure -> _uiState.update { it.copy(refreshing = false, message = r.error.toUiText()) }
            }
        }
    }

    private fun listen(driverId: Long) {
        if (listening?.isActive == true) return
        listening = viewModelScope.launch { events.events(driverId).collect { if (it is DriverEvent.StatusChanged) refresh() } }
    }

    fun resubmit() {
        _uiState.update { it.copy(submitting = true, message = null) }
        viewModelScope.launch {
            when (val r = account.submit()) {
                is ApiResult.Success -> _uiState.update { it.copy(submitting = false, self = r.data) }
                is ApiResult.Failure -> _uiState.update { it.copy(submitting = false, message = r.error.toUiText()) }
            }
        }
    }

    fun consumeDestination() = _uiState.update { it.copy(destination = null) }
}

@Composable
fun StatusRoute(
    suspendedMode: Boolean,
    onDestination: (GateDestination) -> Unit,
    onOpenPhoto: (String) -> Unit,
    onEdit: (String?) -> Unit,
    onLogout: () -> Unit,
    viewModel: StatusViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }
    LaunchedEffect(state.destination) { state.destination?.let { viewModel.consumeDestination(); onDestination(it) } }
    StatusScreen(state, suspendedMode, viewModel::refresh, viewModel::resubmit, onOpenPhoto, onEdit, onLogout)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatusScreen(
    state: StatusUiState,
    suspendedMode: Boolean,
    onRefresh: () -> Unit,
    onResubmit: () -> Unit,
    onOpenPhoto: (String) -> Unit,
    onEdit: (String?) -> Unit,
    onLogout: () -> Unit,
) {
    val self = state.self
    Column(Modifier.fillMaxSize().background(MabiColors.Background)) {
        LightStatusBarIcons()
        Row(Modifier.fillMaxWidth().background(MabiColors.Navy).statusBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            MabiGoLogoHorizontal(onDark = true, modifier = Modifier.width(140.dp))
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onLogout) { Text(stringResource(R.string.action_logout), color = MabiColors.Muted) }
        }
        PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = onRefresh, modifier = Modifier.weight(1f)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OfflineBanner(state.isOnline, onRefresh)
                state.message?.let { Text(it.asString(), color = MabiColors.Navy, modifier = Modifier.fillMaxWidth().background(MabiColors.AmberTint, RoundedCornerShape(12.dp)).padding(12.dp)) }
                if (self == null) return@Column
                if (suspendedMode || self.status == DriverStatus.Suspended || self.license.expired) {
                    SuspendedContent(self, onOpenPhoto, onEdit)
                } else {
                    WaitingContent(self, state.submitting, onResubmit, onOpenPhoto, onEdit)
                }
            }
        }
        Box(Modifier.navigationBarsPadding()) { PoweredByEAJ() }
    }
}

@Composable
private fun WaitingContent(self: DriverSelfDto, submitting: Boolean, onResubmit: () -> Unit, onOpenPhoto: (String) -> Unit, onEdit: (String?) -> Unit) {
    Text(stringResource(R.string.waiting_title), style = MaterialTheme.typography.headlineSmall, color = MabiColors.Navy)
    Text(stringResource(R.string.waiting_body), style = MaterialTheme.typography.bodyMedium, color = MabiColors.Slate)
    // Timeline: Submitted -> Under review -> Approved
    val submitted = self.submittedAt != null
    val reviewing = self.status == DriverStatus.Pending
    Column(Modifier.fillMaxWidth().background(MabiColors.White, RoundedCornerShape(18.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TimelineRow(stringResource(R.string.timeline_submitted), done = submitted, current = false)
        TimelineRow(stringResource(R.string.timeline_review), done = false, current = reviewing)
        TimelineRow(stringResource(R.string.timeline_approved), done = self.status == DriverStatus.Approved, current = false)
    }
    when (self.status) {
        DriverStatus.Rejected -> Notice(stringResource(R.string.waiting_rejected_title), self.statusReason ?: stringResource(R.string.waiting_rejected_body), StatusTone.Danger)
        DriverStatus.Resubmit -> Notice(stringResource(R.string.waiting_resubmit_title), self.statusReason ?: stringResource(R.string.waiting_resubmit_body), StatusTone.Warning)
        else -> Unit
    }
    val toFix = self.documents.filter { it.status == "rejected" } + self.missingDocuments.map { DocumentDto(it, status = "missing") }
    toFix.forEach { doc -> ReuploadRow(doc, onOpenPhoto) }
    if (self.status == DriverStatus.Rejected || self.status == DriverStatus.Resubmit) {
        MabiButton(stringResource(R.string.waiting_edit_details), onClick = { onEdit(null) }, style = MabiButtonStyle.Ghost, modifier = Modifier.fillMaxWidth())
        MabiButton(stringResource(R.string.waiting_resubmit), onClick = onResubmit, loading = submitting, enabled = toFix.isEmpty(), modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun SuspendedContent(self: DriverSelfDto, onOpenPhoto: (String) -> Unit, onEdit: (String?) -> Unit) {
    val expired = self.license.expired
    Text(stringResource(if (expired) R.string.suspended_license_title else R.string.suspended_title), style = MaterialTheme.typography.headlineSmall, color = MabiColors.Danger)
    Notice(
        stringResource(R.string.suspended_reason),
        self.statusReason ?: stringResource(if (expired) R.string.suspended_license_body else R.string.suspended_body),
        StatusTone.Danger,
    )
    Text(stringResource(R.string.suspended_how_to_fix), style = MaterialTheme.typography.bodyMedium, color = MabiColors.Ink)
    MabiButton(stringResource(R.string.suspended_update_license), onClick = { onEdit("License") }, modifier = Modifier.fillMaxWidth())
    listOf(DocType.LICENSE_FRONT, DocType.LICENSE_BACK, DocType.SELFIE).forEach { type ->
        ReuploadRow(self.document(type) ?: DocumentDto(type, status = "missing"), onOpenPhoto)
    }
}

@Composable
private fun TimelineRow(label: String, done: Boolean, current: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(16.dp).background(when { done -> MabiColors.Success; current -> MabiColors.Amber; else -> MabiColors.Disabled }, CircleShape))
        Spacer(Modifier.width(10.dp))
        Text(label, style = if (current) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium, color = MabiColors.Navy)
    }
}

@Composable
private fun Notice(title: String, body: String, tone: StatusTone) {
    Column(Modifier.fillMaxWidth().background(tone.container, RoundedCornerShape(14.dp)).padding(14.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = tone.content)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MabiColors.Ink)
    }
}

/** "Please re-upload: License back (blurry)" -> straight to that photo. */
@Composable
private fun ReuploadRow(doc: DocumentDto, onOpenPhoto: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().background(MabiColors.White, RoundedCornerShape(14.dp)).padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.reupload_label, stringResource(documentLabelRes(doc.type))), style = MaterialTheme.typography.titleSmall, color = MabiColors.Navy)
            doc.rejectReason?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MabiColors.Danger) }
            if (doc.status == "missing") StatusChip(stringResource(R.string.doc_status_missing), StatusTone.Neutral)
        }
        MabiButton(stringResource(R.string.reupload_action), onClick = { onOpenPhoto(doc.type) }, style = MabiButtonStyle.Dark)
    }
}

@Preview(widthDp = 360, heightDp = 760)
@Composable
private fun StatusPreview() {
    MabiGoTheme {
        StatusScreen(
            StatusUiState(refreshing = false, self = DriverSelfDto(1, status = DriverStatus.Resubmit, statusReason = "Please re-upload the back of your license.",
                submittedAt = "2026-11-28T08:00:00+08:00", documents = listOf(DocumentDto("license_back", status = "rejected", rejectReason = "Blurry")))),
            false, {}, {}, {}, {}, {},
        )
    }
}
