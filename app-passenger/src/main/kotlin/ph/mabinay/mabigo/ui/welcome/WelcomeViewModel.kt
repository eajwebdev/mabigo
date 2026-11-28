package ph.mabinay.mabigo.ui.welcome

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ph.mabinay.mabigo.R
import ph.mabinay.mabigo.core.network.ApiResult
import ph.mabinay.mabigo.core.network.NetworkMonitor
import ph.mabinay.mabigo.core.network.error.ApiError
import ph.mabinay.mabigo.core.network.error.ApiErrorCode
import ph.mabinay.mabigo.data.GuestRepository
import ph.mabinay.mabigo.core.model.format.PhPhone
import ph.mabinay.mabigo.core.ui.UiText
import ph.mabinay.mabigo.core.ui.toUiText
import javax.inject.Inject

data class WelcomeUiState(
    val name: String = "",
    val phone: String = "",
    val privacyAccepted: Boolean = false,
    val nameError: UiText? = null,
    val phoneError: UiText? = null,
    val privacyError: Boolean = false,
    /** The LGU turned on `require_passenger_otp`: a 6-digit SMS code is needed. */
    val otpRequired: Boolean = false,
    val otpCode: String = "",
    val otpSentTo: String? = null,
    val submitting: Boolean = false,
    val message: UiText? = null,
    val blockedMessage: UiText? = null,
    val isOnline: Boolean = true,
    val done: Boolean = false,
)

/** First launch: name + mobile once, then a guest session. No OTP unless the API asks for it. */
@HiltViewModel
class WelcomeViewModel @Inject constructor(
    private val guests: GuestRepository,
    networkMonitor: NetworkMonitor,
) : ViewModel() {

    private val _uiState = MutableStateFlow(WelcomeUiState())
    val uiState: StateFlow<WelcomeUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            guests.profile.first()?.let { saved ->
                _uiState.update { it.copy(name = saved.name, phone = PhPhone.display(saved.mobile), privacyAccepted = true) }
            }
        }
        viewModelScope.launch { networkMonitor.isOnline.collect { on -> _uiState.update { it.copy(isOnline = on) } } }
    }

    fun onNameChange(value: String) = _uiState.update { it.copy(name = value.take(150), nameError = null) }

    fun onPhoneChange(value: String) = _uiState.update { it.copy(phone = PhPhone.formatAsTyped(value), phoneError = null) }

    fun onPrivacyChange(accepted: Boolean) = _uiState.update { it.copy(privacyAccepted = accepted, privacyError = false) }

    fun onOtpChange(value: String) = _uiState.update { it.copy(otpCode = value.filter(Char::isDigit).take(6), message = null) }

    fun dismissMessage() = _uiState.update { it.copy(message = null) }

    fun submit() {
        val s = _uiState.value
        val nameError = if (s.name.trim().length < 2) UiText.Res(R.string.welcome_error_name) else null
        val phoneError = if (!PhPhone.isValid(s.phone)) UiText.Res(R.string.welcome_error_phone) else null
        val otpMissing = s.otpRequired && s.otpCode.length != 6
        if (nameError != null || phoneError != null || !s.privacyAccepted || otpMissing) {
            _uiState.update {
                it.copy(
                    nameError = nameError,
                    phoneError = phoneError,
                    privacyError = !s.privacyAccepted,
                    message = if (otpMissing) UiText.Res(R.string.welcome_error_otp) else null,
                )
            }
            return
        }
        _uiState.update { it.copy(submitting = true, message = null) }
        viewModelScope.launch {
            val result = guests.startSession(s.name, s.phone, s.otpCode.takeIf { s.otpRequired })
            when (result) {
                is ApiResult.Success -> _uiState.update { it.copy(submitting = false, done = true) }
                is ApiResult.Failure -> handleError(result.error)
            }
        }
    }

    fun resendOtp() = requestOtp()

    private fun requestOtp() {
        val phone = _uiState.value.phone
        viewModelScope.launch {
            when (val r = guests.requestOtp(phone)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(otpSentTo = PhPhone.display(phone), message = UiText.Res(R.string.welcome_otp_sent, listOf(PhPhone.display(phone))))
                }
                is ApiResult.Failure -> _uiState.update { it.copy(message = r.error.toUiText()) }
            }
        }
    }

    private fun handleError(error: ApiError) {
        _uiState.update { it.copy(submitting = false) }
        when {
            error is ApiError.Blocked -> _uiState.update { it.copy(blockedMessage = error.toUiText()) }
            error is ApiError.OtpRequired -> {
                _uiState.update { it.copy(otpRequired = true, message = UiText.Res(R.string.welcome_otp_needed)) }
                requestOtp()
            }
            error is ApiError.ValidationFailed && (error.fieldErrors.containsKey("name") || error.fieldErrors.containsKey("phone")) ->
                _uiState.update {
                    it.copy(
                        nameError = error.firstErrorFor("name")?.let(UiText::Raw),
                        phoneError = error.firstErrorFor("phone")?.let(UiText::Raw),
                    )
                }
            error.code in OTP_ERRORS -> _uiState.update { it.copy(message = error.toUiText(), otpCode = "") }
            else -> _uiState.update { it.copy(message = error.toUiText()) }
        }
    }

    private companion object {
        val OTP_ERRORS = setOf(ApiErrorCode.OTP_INVALID, ApiErrorCode.OTP_EXPIRED, ApiErrorCode.OTP_TOO_MANY_ATTEMPTS, ApiErrorCode.OTP_RATE_LIMITED)
    }
}
