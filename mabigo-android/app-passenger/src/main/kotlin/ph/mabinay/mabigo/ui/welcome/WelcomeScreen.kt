package ph.mabinay.mabigo.ui.welcome

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import ph.mabinay.mabigo.R
import ph.mabinay.mabigo.core.designsystem.R as DsR
import ph.mabinay.mabigo.core.designsystem.brand.MabiGoLogoStacked
import ph.mabinay.mabigo.core.designsystem.component.MabiButton
import ph.mabinay.mabigo.core.designsystem.component.MabiTextField
import ph.mabinay.mabigo.core.designsystem.eaj.PoweredByEAJ
import ph.mabinay.mabigo.core.designsystem.theme.MabiColors
import ph.mabinay.mabigo.core.designsystem.theme.MabiGoTheme
import ph.mabinay.mabigo.core.model.format.PhPhone
import ph.mabinay.mabigo.core.ui.BlockedNotice
import ph.mabinay.mabigo.core.ui.ContinueWithGoogleButton
import ph.mabinay.mabigo.core.ui.OfflineBanner
import ph.mabinay.mabigo.core.ui.OrDivider
import ph.mabinay.mabigo.core.ui.openUrl
import ph.mabinay.mabigo.core.ui.requestGoogleIdToken

@Composable
fun WelcomeRoute(
    onDone: () -> Unit,
    privacyUrl: String?,
    lguHotline: String?,
    googleClientId: String? = null,
    viewModel: WelcomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.done) { if (state.done) onDone() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    WelcomeScreen(
        state = state,
        lguHotline = lguHotline,
        onNameChange = viewModel::onNameChange,
        onPhoneChange = viewModel::onPhoneChange,
        onPrivacyChange = viewModel::onPrivacyChange,
        onOtpChange = viewModel::onOtpChange,
        onResendOtp = viewModel::resendOtp,
        onOpenPrivacy = { privacyUrl?.let { openUrl(context, it) } },
        onSubmit = viewModel::submit,
        onGoogle = googleClientId?.let { id ->
            {
                viewModel.onGoogleStarted()
                scope.launch { viewModel.onGoogleResult(requestGoogleIdToken(context, id)) }
                Unit
            }
        },
    )
}

@Composable
fun WelcomeScreen(
    state: WelcomeUiState,
    lguHotline: String?,
    onNameChange: (String) -> Unit,
    onPhoneChange: (String) -> Unit,
    onPrivacyChange: (Boolean) -> Unit,
    onOtpChange: (String) -> Unit,
    onResendOtp: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
    /** Null = Google sign-in is not set up by the LGU. */
    onGoogle: (() -> Unit)? = null,
) {
    Column(modifier.fillMaxSize().background(MabiColors.Background)) {
        Column(
            modifier = Modifier
                .weight(1f)
                .statusBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            OfflineBanner(state.isOnline, onRetry = onSubmit)
            MabiGoLogoStacked(Modifier.width(180.dp))
            Text(
                stringResource(R.string.welcome_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MabiColors.Navy,
            )
            Text(
                stringResource(R.string.welcome_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MabiColors.Slate, textAlign = TextAlign.Center,
            )

            val blocked = state.blockedMessage
            if (blocked != null) {
                BlockedNotice(blocked.asString(), lguHotline)
                return@Column
            }

            Column(
                Modifier
                    .fillMaxWidth()
                    .background(MabiColors.White, RoundedCornerShape(18.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (onGoogle != null && state.googleEmail == null) {
                    ContinueWithGoogleButton(onGoogle, loading = state.googleBusy)
                    OrDivider(Modifier.padding(vertical = 6.dp))
                }
                MabiTextField(
                    value = state.name,
                    onValueChange = onNameChange,
                    label = stringResource(R.string.welcome_name),
                    placeholder = stringResource(R.string.welcome_name_hint),
                    error = state.nameError?.asString(),
                    leadingIcon = DsR.drawable.ic_mabi_person,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                )
                MabiTextField(
                    value = state.phone,
                    onValueChange = onPhoneChange,
                    format = PhPhone::formatAsTyped,
                    label = stringResource(R.string.welcome_phone),
                    placeholder = stringResource(R.string.welcome_phone_hint),
                    supportingText = stringResource(R.string.welcome_phone_help),
                    error = state.phoneError?.asString(),
                    leadingIcon = DsR.drawable.ic_mabi_call,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Done),
                )
                if (state.otpRequired) {
                    MabiTextField(
                        value = state.otpCode,
                        onValueChange = onOtpChange,
                        label = stringResource(R.string.welcome_otp),
                        supportingText = state.otpSentTo?.let { stringResource(R.string.welcome_otp_help, it) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    )
                    TextButton(onClick = onResendOtp) { Text(stringResource(R.string.welcome_otp_resend)) }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        // One control (box + text) for TalkBack, 48 dp tall.
                        .toggleable(value = state.privacyAccepted, role = Role.Checkbox, onValueChange = onPrivacyChange),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = state.privacyAccepted,
                        onCheckedChange = null,
                        colors = CheckboxDefaults.colors(checkedColor = MabiColors.Pink, uncheckedColor = if (state.privacyError) MabiColors.Danger else MabiColors.Slate),
                    )
                    Text(
                        stringResource(R.string.welcome_privacy),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state.privacyError) MabiColors.Danger else MabiColors.Ink,
                        modifier = Modifier.weight(1f),
                    )
                }
                TextButton(onClick = onOpenPrivacy) { Text(stringResource(R.string.welcome_privacy_read)) }
            }

            state.message?.let {
                Text(
                    it.asString(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MabiColors.Navy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MabiColors.AmberTint, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                )
            }

            MabiButton(
                text = stringResource(R.string.welcome_continue),
                onClick = onSubmit,
                loading = state.submitting,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(stringResource(R.string.welcome_no_account), style = MaterialTheme.typography.bodySmall, color = MabiColors.Slate)
            Spacer(Modifier.height(8.dp))
        }
        Box(Modifier.navigationBarsPadding()) { PoweredByEAJ() }
    }
}

@Preview(widthDp = 360, heightDp = 760)
@Composable
private fun WelcomePreview() {
    MabiGoTheme {
        WelcomeScreen(
            state = WelcomeUiState(name = "Juan Dela Cruz", phone = "0917 123 4567", privacyAccepted = true),
            lguHotline = null, onNameChange = {}, onPhoneChange = {}, onPrivacyChange = {}, onOtpChange = {},
            onResendOtp = {}, onOpenPrivacy = {}, onSubmit = {},
        )
    }
}
