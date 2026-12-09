package ph.mabinay.mabigo.driver.ui.login

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.google.android.gms.auth.api.phone.SmsRetriever
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Status
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ph.mabinay.mabigo.core.database.repository.LookupRepository
import ph.mabinay.mabigo.core.designsystem.R as DsR
import ph.mabinay.mabigo.core.designsystem.brand.MabiGoLogoStacked
import ph.mabinay.mabigo.core.designsystem.component.MabiButton
import ph.mabinay.mabigo.core.designsystem.component.MabiTextField
import ph.mabinay.mabigo.core.designsystem.eaj.PoweredByEAJ
import ph.mabinay.mabigo.core.designsystem.theme.MabiColors
import ph.mabinay.mabigo.core.designsystem.theme.MabiGoTheme
import ph.mabinay.mabigo.core.model.format.PhPhone
import ph.mabinay.mabigo.core.network.ApiResult
import ph.mabinay.mabigo.core.network.NetworkMonitor
import ph.mabinay.mabigo.core.network.error.ApiErrorCode
import ph.mabinay.mabigo.core.ui.ContinueWithGoogleButton
import ph.mabinay.mabigo.core.ui.GoogleSignInResult
import ph.mabinay.mabigo.core.ui.OfflineBanner
import ph.mabinay.mabigo.core.ui.OrDivider
import ph.mabinay.mabigo.core.ui.R as UiR
import ph.mabinay.mabigo.core.ui.UiText
import ph.mabinay.mabigo.core.ui.requestGoogleIdToken
import ph.mabinay.mabigo.core.ui.toUiText
import ph.mabinay.mabigo.driver.BuildConfig
import ph.mabinay.mabigo.driver.R
import ph.mabinay.mabigo.driver.data.DriverAccount
import ph.mabinay.mabigo.driver.domain.ApprovalGate
import ph.mabinay.mabigo.driver.domain.GateDestination
import javax.inject.Inject

data class LoginUiState(
    val phone: String = "",
    val code: String = "",
    val codeSent: Boolean = false,
    val busy: Boolean = false,
    val phoneError: UiText? = null,
    val message: UiText? = null,
    /** Only filled in debug builds (the API returns it only in local debug). */
    val debugCode: String? = null,
    val isOnline: Boolean = true,
    val destination: GateDestination? = null,
    /** Null = Google sign-in is not set up by the LGU. */
    val googleClientId: String? = null,
    val googleBusy: Boolean = false,
    /** Google account waiting for the SMS check that links it to this driver. */
    val googleIdToken: String? = null,
    /** False = the LGU has no SMS provider yet: sign in with Google, then type the number. */
    val smsReady: Boolean = true,
    /** Google account chosen; the server needs the driver's number (no SMS available). */
    val googleNeedsPhone: Boolean = false,
)

/** Mobile number -> 6-digit SMS code (prompt 08 screen 1), or Google once the number was verified. */
@HiltViewModel
class LoginViewModel @Inject constructor(
    private val account: DriverAccount,
    lookups: LookupRepository,
    networkMonitor: NetworkMonitor,
) : ViewModel() {
    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch { networkMonitor.isOnline.collect { on -> _uiState.update { it.copy(isOnline = on) } } }
        viewModelScope.launch { lookups.config.collect { cfg -> _uiState.update { it.copy(googleClientId = cfg.googleClientId, smsReady = cfg.smsReady) } } }
        viewModelScope.launch { lookups.refreshConfig() }
    }

    fun onGoogleStarted() = _uiState.update { it.copy(googleBusy = true, message = null) }

    fun onGoogleResult(result: GoogleSignInResult) {
        val token = (result as? GoogleSignInResult.Token)?.idToken
        if (token == null) {
            _uiState.update { it.copy(googleBusy = false, message = if (result == GoogleSignInResult.Failed) UiText.Res(UiR.string.google_failed) else null) }
            return
        }
        viewModelScope.launch {
            when (val r = account.google(token)) {
                is ApiResult.Success -> {
                    val driver = r.data.driver
                    _uiState.update {
                        if (r.data.linked && driver != null) it.copy(googleBusy = false, destination = ApprovalGate.destination(true, driver))
                        else if (r.data.phoneRequired) it.copy(googleBusy = false, googleIdToken = token, googleNeedsPhone = true, message = UiText.Res(R.string.login_google_enter_phone, listOf(r.data.email.orEmpty())))
                        else it.copy(googleBusy = false, googleIdToken = token, message = UiText.Res(UiR.string.google_verify_phone, listOf(r.data.email.orEmpty())))
                    }
                }
                is ApiResult.Failure -> _uiState.update { it.copy(googleBusy = false, message = r.error.toUiText()) }
            }
        }
    }

    /** No SMS: sends the typed number with the chosen Google account to create / open the driver account. */
    fun continueWithGooglePhone() {
        val s = _uiState.value
        val token = s.googleIdToken ?: return
        if (!PhPhone.isValid(s.phone)) {
            _uiState.update { it.copy(phoneError = UiText.Res(R.string.login_error_phone)) }
            return
        }
        if (s.busy) return
        _uiState.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            when (val r = account.google(token, s.phone)) {
                is ApiResult.Success -> _uiState.update {
                    val driver = r.data.driver
                    if (r.data.linked && driver != null) it.copy(busy = false, destination = ApprovalGate.destination(true, driver))
                    else it.copy(busy = false, message = UiText.Res(UiR.string.google_failed))
                }
                is ApiResult.Failure -> _uiState.update {
                    // An expired Google token (1 hour): choose the account again.
                    val expired = r.error.code == ApiErrorCode.GOOGLE_TOKEN_INVALID
                    it.copy(
                        busy = false, message = r.error.toUiText(),
                        phoneError = r.error.fieldErrors["phone"]?.firstOrNull()?.let(UiText::Raw),
                        googleIdToken = if (expired) null else it.googleIdToken, googleNeedsPhone = !expired && it.googleNeedsPhone,
                    )
                }
            }
        }
    }

    fun useAnotherGoogleAccount() = _uiState.update { it.copy(googleIdToken = null, googleNeedsPhone = false, message = null) }

    fun onPhoneChange(v: String) = _uiState.update { it.copy(phone = PhPhone.formatAsTyped(v), phoneError = null) }

    fun onCodeChange(v: String) {
        _uiState.update { it.copy(code = v.filter(Char::isDigit).take(6), message = null) }
        if (_uiState.value.code.length == 6) verify()
    }

    fun requestCode() {
        val phone = _uiState.value.phone
        if (!PhPhone.isValid(phone)) {
            _uiState.update { it.copy(phoneError = UiText.Res(R.string.login_error_phone)) }
            return
        }
        _uiState.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            when (val r = account.requestOtp(phone)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(busy = false, codeSent = true, debugCode = r.data.debugCode.takeIf { BuildConfig.DEBUG }, message = UiText.Res(R.string.login_code_sent, listOf(PhPhone.display(phone))))
                }
                is ApiResult.Failure -> _uiState.update { it.copy(busy = false, message = r.error.toUiText(), phoneError = r.error.fieldErrors["phone"]?.firstOrNull()?.let(UiText::Raw)) }
            }
        }
    }

    fun verify() {
        val s = _uiState.value
        if (s.code.length != 6 || s.busy) return
        _uiState.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            when (val r = account.verifyOtp(s.phone, s.code, s.googleIdToken)) {
                is ApiResult.Success -> _uiState.update { it.copy(busy = false, destination = ApprovalGate.destination(true, r.data)) }
                is ApiResult.Failure -> _uiState.update {
                    // Google tokens last one hour: the driver can tap Google again, or continue without it.
                    val token = it.googleIdToken.takeIf { r.error.code != ApiErrorCode.GOOGLE_TOKEN_INVALID && r.error.code != "GOOGLE_IN_USE" }
                    it.copy(busy = false, code = "", googleIdToken = token, message = r.error.toUiText())
                }
            }
        }
    }

    fun changeNumber() = _uiState.update { it.copy(codeSent = false, code = "", debugCode = null, message = null) }
}

@Composable
fun LoginRoute(onDone: (GateDestination) -> Unit, viewModel: LoginViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.destination) { state.destination?.let(onDone) }
    if (state.codeSent) SmsUserConsent(onCode = viewModel::onCodeChange)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    LoginScreen(
        state, viewModel::onPhoneChange, viewModel::onCodeChange, viewModel::requestCode, viewModel::verify, viewModel::changeNumber,
        onGooglePhone = viewModel::continueWithGooglePhone,
        onOtherGoogle = viewModel::useAnotherGoogleAccount,
        onGoogle = {
            state.googleClientId?.let { id ->
                viewModel.onGoogleStarted()
                scope.launch { viewModel.onGoogleResult(requestGoogleIdToken(context, id)) }
            }
        },
    )
}

/**
 * SMS User Consent API: Android asks the driver to share the one incoming SMS with the app,
 * no READ_SMS permission. Works wherever Google Play services is present (API 23+).
 */
@Composable
private fun SmsUserConsent(onCode: (String) -> Unit) {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val sms = result.data?.getStringExtra(SmsRetriever.EXTRA_SMS_MESSAGE).orEmpty()
            Regex("\\b(\\d{6})\\b").find(sms)?.groupValues?.get(1)?.let(onCode)
        }
    }
    DisposableEffect(Unit) {
        runCatching { SmsRetriever.getClient(context).startSmsUserConsent(null) }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                if (intent?.action != SmsRetriever.SMS_RETRIEVED_ACTION) return
                val extras = intent.extras ?: return
                @Suppress("DEPRECATION")
                val status = extras.get(SmsRetriever.EXTRA_STATUS) as? Status ?: return
                if (status.statusCode == CommonStatusCodes.SUCCESS) {
                    @Suppress("DEPRECATION")
                    val consent = extras.getParcelable<Intent>(SmsRetriever.EXTRA_CONSENT_INTENT)
                    if (consent != null) runCatching { launcher.launch(consent) }
                }
            }
        }
        ContextCompat.registerReceiver(context, receiver, IntentFilter(SmsRetriever.SMS_RETRIEVED_ACTION), SmsRetriever.SEND_PERMISSION, null, ContextCompat.RECEIVER_EXPORTED)
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }
}

@Composable
fun LoginScreen(
    state: LoginUiState,
    onPhoneChange: (String) -> Unit,
    onCodeChange: (String) -> Unit,
    onRequestCode: () -> Unit,
    onVerify: () -> Unit,
    onChangeNumber: () -> Unit,
    onGoogle: () -> Unit = {},
    onGooglePhone: () -> Unit = {},
    onOtherGoogle: () -> Unit = {},
) {
    Column(Modifier.fillMaxSize().background(MabiColors.Background)) {
        Column(
            Modifier.weight(1f).statusBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OfflineBanner(state.isOnline, onRequestCode)
            MabiGoLogoStacked(Modifier.width(170.dp))
            Text(stringResource(R.string.login_title), style = MaterialTheme.typography.headlineSmall, color = MabiColors.Navy)
            Text(stringResource(if (state.smsReady) R.string.login_subtitle else R.string.login_subtitle_google), style = MaterialTheme.typography.bodyMedium, color = MabiColors.Slate, textAlign = TextAlign.Center)
            Column(
                Modifier.fillMaxWidth().background(MabiColors.White, RoundedCornerShape(18.dp)).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!state.smsReady) {
                    GoogleOnlyLogin(state, onPhoneChange, onGoogle, onGooglePhone, onOtherGoogle)
                    return@Column
                }
                MabiTextField(
                    value = state.phone, onValueChange = onPhoneChange, format = PhPhone::formatAsTyped, label = stringResource(R.string.login_phone),
                    placeholder = "09XX XXX XXXX", error = state.phoneError?.asString(), enabled = !state.codeSent,
                    leadingIcon = DsR.drawable.ic_mabi_call, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                )
                if (state.codeSent) {
                    MabiTextField(
                        value = state.code, onValueChange = onCodeChange, label = stringResource(R.string.login_code),
                        supportingText = state.debugCode?.let { stringResource(R.string.login_debug_code, it) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    )
                    MabiButton(stringResource(R.string.login_verify), onClick = onVerify, loading = state.busy, enabled = state.code.length == 6, modifier = Modifier.fillMaxWidth())
                    TextButton(onClick = onChangeNumber) { Text(stringResource(R.string.login_change_number)) }
                    TextButton(onClick = onRequestCode) { Text(stringResource(R.string.login_resend)) }
                } else {
                    MabiButton(stringResource(R.string.login_send_code), onClick = onRequestCode, loading = state.busy, modifier = Modifier.fillMaxWidth())
                    if (state.googleClientId != null && state.googleIdToken == null) {
                        OrDivider(Modifier.padding(vertical = 4.dp))
                        ContinueWithGoogleButton(onGoogle, loading = state.googleBusy)
                    }
                }
            }
            state.message?.let {
                Text(it.asString(), style = MaterialTheme.typography.bodyMedium, color = MabiColors.Navy, modifier = Modifier.fillMaxWidth().background(MabiColors.AmberTint, RoundedCornerShape(12.dp)).padding(12.dp))
            }
            Text(stringResource(R.string.login_lgu_note), style = MaterialTheme.typography.bodySmall, color = MabiColors.Slate)
        }
        Box(Modifier.navigationBarsPadding()) { PoweredByEAJ() }
    }
}

/** No SMS provider yet: Google account first, then the mobile number (checked by the LGU on approval). */
@Composable
private fun GoogleOnlyLogin(
    state: LoginUiState,
    onPhoneChange: (String) -> Unit,
    onGoogle: () -> Unit,
    onGooglePhone: () -> Unit,
    onOtherGoogle: () -> Unit,
) {
    when {
        state.googleNeedsPhone -> {
            MabiTextField(
                value = state.phone, onValueChange = onPhoneChange, format = PhPhone::formatAsTyped, label = stringResource(R.string.login_phone),
                placeholder = "09XX XXX XXXX", error = state.phoneError?.asString(),
                leadingIcon = DsR.drawable.ic_mabi_call, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            )
            MabiButton(stringResource(R.string.login_continue), onClick = onGooglePhone, loading = state.busy, modifier = Modifier.fillMaxWidth())
            TextButton(onClick = onOtherGoogle) { Text(stringResource(R.string.login_other_google)) }
        }
        state.googleClientId != null -> ContinueWithGoogleButton(onGoogle, loading = state.googleBusy)
        else -> Text(stringResource(R.string.login_unavailable), style = MaterialTheme.typography.bodyMedium, color = MabiColors.Navy)
    }
}

@Preview(widthDp = 360, heightDp = 720)
@Composable
private fun LoginPreview() {
    MabiGoTheme { LoginScreen(LoginUiState(phone = "0917 123 4567", codeSent = true), {}, {}, {}, {}, {}) }
}
