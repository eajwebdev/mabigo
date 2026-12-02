package ph.mabinay.mabigo.ui.profile

import ph.mabinay.mabigo.core.ui.R as UiR
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ph.mabinay.mabigo.R
import ph.mabinay.mabigo.core.designsystem.R as DsR
import ph.mabinay.mabigo.core.designsystem.component.MabiButton
import ph.mabinay.mabigo.core.designsystem.component.MabiButtonStyle
import ph.mabinay.mabigo.core.designsystem.component.MabiTextField
import ph.mabinay.mabigo.core.designsystem.theme.MabiColors
import ph.mabinay.mabigo.core.designsystem.theme.MabiGoTheme
import ph.mabinay.mabigo.core.network.ApiResult
import ph.mabinay.mabigo.core.network.NetworkMonitor
import ph.mabinay.mabigo.core.network.error.ApiError
import ph.mabinay.mabigo.data.GuestRepository
import ph.mabinay.mabigo.core.ui.OfflineBanner
import ph.mabinay.mabigo.core.ui.ScreenHeader
import ph.mabinay.mabigo.core.model.format.PhPhone
import ph.mabinay.mabigo.core.ui.UiText
import ph.mabinay.mabigo.core.ui.toUiText
import javax.inject.Inject

data class ProfileUiState(
    val name: String = "",
    val phone: String = "",
    val nameError: UiText? = null,
    val phoneError: UiText? = null,
    val otpRequired: Boolean = false,
    val otpCode: String = "",
    val saving: Boolean = false,
    val message: UiText? = null,
    val confirmClear: Boolean = false,
    val cleared: Boolean = false,
    val isOnline: Boolean = true,
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val guests: GuestRepository,
    networkMonitor: NetworkMonitor,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            guests.profile.first()?.let { p -> _uiState.update { it.copy(name = p.name, phone = PhPhone.display(p.mobile)) } }
        }
        viewModelScope.launch { networkMonitor.isOnline.collect { on -> _uiState.update { it.copy(isOnline = on) } } }
    }

    fun onNameChange(v: String) = _uiState.update { it.copy(name = v.take(150), nameError = null, message = null) }

    fun onPhoneChange(v: String) = _uiState.update { it.copy(phone = PhPhone.formatAsTyped(v), phoneError = null, message = null) }

    fun onOtpChange(v: String) = _uiState.update { it.copy(otpCode = v.filter(Char::isDigit).take(6)) }

    fun save() {
        val s = _uiState.value
        val nameError = if (s.name.trim().length < 2) UiText.Res(R.string.welcome_error_name) else null
        val phoneError = if (!PhPhone.isValid(s.phone)) UiText.Res(R.string.welcome_error_phone) else null
        if (nameError != null || phoneError != null) {
            _uiState.update { it.copy(nameError = nameError, phoneError = phoneError) }
            return
        }
        _uiState.update { it.copy(saving = true, message = null) }
        viewModelScope.launch {
            when (val r = guests.updateProfile(s.name, s.phone, s.otpCode.takeIf { s.otpRequired && it.length == 6 })) {
                is ApiResult.Success -> _uiState.update { it.copy(saving = false, otpRequired = false, otpCode = "", message = UiText.Res(R.string.profile_saved)) }
                is ApiResult.Failure -> {
                    val e = r.error
                    if (e is ApiError.OtpRequired) {
                        guests.requestOtp(s.phone)
                        _uiState.update { it.copy(saving = false, otpRequired = true, message = UiText.Res(R.string.welcome_otp_needed)) }
                    } else if (e is ApiError.ValidationFailed) {
                        _uiState.update {
                            it.copy(saving = false, nameError = e.firstErrorFor("name")?.let(UiText::Raw), phoneError = e.firstErrorFor("phone")?.let(UiText::Raw), message = e.toUiText())
                        }
                    } else {
                        _uiState.update { it.copy(saving = false, message = e.toUiText()) }
                    }
                }
            }
        }
    }

    fun askClear() = _uiState.update { it.copy(confirmClear = true) }

    fun dismissClear() = _uiState.update { it.copy(confirmClear = false) }

    fun clear() {
        _uiState.update { it.copy(confirmClear = false) }
        viewModelScope.launch {
            guests.clearAll()
            _uiState.update { it.copy(cleared = true) }
        }
    }
}

@Composable
fun ProfileRoute(onBack: () -> Unit, onCleared: () -> Unit, viewModel: ProfileViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.cleared) { if (state.cleared) onCleared() }
    ProfileScreen(state, onBack, viewModel::onNameChange, viewModel::onPhoneChange, viewModel::onOtpChange, viewModel::save, viewModel::askClear)
    if (state.confirmClear) {
        AlertDialog(
            onDismissRequest = viewModel::dismissClear,
            title = { Text(stringResource(R.string.profile_clear_title)) },
            text = { Text(stringResource(R.string.profile_clear_body)) },
            confirmButton = { TextButton(onClick = viewModel::clear) { Text(stringResource(R.string.profile_clear_confirm), color = MabiColors.Danger) } },
            dismissButton = { TextButton(onClick = viewModel::dismissClear) { Text(stringResource(UiR.string.action_cancel)) } },
        )
    }
}

@Composable
fun ProfileScreen(
    state: ProfileUiState,
    onBack: () -> Unit,
    onNameChange: (String) -> Unit,
    onPhoneChange: (String) -> Unit,
    onOtpChange: (String) -> Unit,
    onSave: () -> Unit,
    onClear: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(MabiColors.Background)) {
        ScreenHeader(stringResource(R.string.profile_title), onBack)
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(16.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OfflineBanner(state.isOnline, onSave)
            Text(stringResource(R.string.profile_intro), style = MaterialTheme.typography.bodyMedium, color = MabiColors.Slate)
            MabiTextField(
                value = state.name, onValueChange = onNameChange, label = stringResource(R.string.welcome_name),
                error = state.nameError?.asString(), leadingIcon = DsR.drawable.ic_mabi_person,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            )
            MabiTextField(
                value = state.phone, onValueChange = onPhoneChange, format = PhPhone::formatAsTyped, label = stringResource(R.string.welcome_phone),
                placeholder = stringResource(R.string.welcome_phone_hint), error = state.phoneError?.asString(),
                leadingIcon = DsR.drawable.ic_mabi_call, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            )
            if (state.otpRequired) {
                MabiTextField(value = state.otpCode, onValueChange = onOtpChange, label = stringResource(R.string.welcome_otp), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword))
            }
            state.message?.let {
                Text(it.asString(), style = MaterialTheme.typography.bodyMedium, color = MabiColors.Navy, modifier = Modifier.fillMaxWidth().background(MabiColors.AmberTint, RoundedCornerShape(12.dp)).padding(12.dp))
            }
            MabiButton(stringResource(R.string.profile_save), onClick = onSave, loading = state.saving, modifier = Modifier.fillMaxWidth())
            Text(stringResource(R.string.profile_clear_hint), style = MaterialTheme.typography.bodySmall, color = MabiColors.Slate)
            MabiButton(stringResource(R.string.profile_clear), onClick = onClear, style = MabiButtonStyle.Ghost, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun ProfilePreview() {
    MabiGoTheme { ProfileScreen(ProfileUiState(name = "Juan Dela Cruz", phone = "0917 123 4567"), {}, {}, {}, {}, {}, {}) }
}
