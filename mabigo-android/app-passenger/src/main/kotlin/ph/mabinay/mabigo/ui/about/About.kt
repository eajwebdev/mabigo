package ph.mabinay.mabigo.ui.about

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ph.mabinay.mabigo.BuildConfig
import ph.mabinay.mabigo.R
import ph.mabinay.mabigo.core.database.repository.LookupRepository
import ph.mabinay.mabigo.core.designsystem.brand.MabiGoLogoStacked
import ph.mabinay.mabigo.core.designsystem.component.MabiButton
import ph.mabinay.mabigo.core.designsystem.component.MabiButtonStyle
import ph.mabinay.mabigo.core.designsystem.eaj.EajAboutCard
import ph.mabinay.mabigo.core.designsystem.eaj.PoweredByEAJ
import ph.mabinay.mabigo.core.designsystem.theme.MabiColors
import ph.mabinay.mabigo.core.designsystem.theme.MabiGoTheme
import ph.mabinay.mabigo.core.model.MabiGoEnvironment
import ph.mabinay.mabigo.core.ui.LegalLinks
import ph.mabinay.mabigo.core.ui.LegalUrls
import ph.mabinay.mabigo.core.ui.ScreenHeader
import ph.mabinay.mabigo.core.ui.dial
import ph.mabinay.mabigo.core.ui.openUrl
import javax.inject.Inject

data class AboutUiState(
    val versionName: String = BuildConfig.VERSION_NAME,
    val versionCode: Int = BuildConfig.VERSION_CODE,
    val privacyUrl: String? = null,
    val termsUrl: String? = null,
    val lguHotline: String? = null,
    val showDevTools: Boolean = BuildConfig.DEBUG,
    val googleClientId: String? = null,
)

@HiltViewModel
class AboutViewModel @Inject constructor(private val lookups: LookupRepository, env: MabiGoEnvironment) : ViewModel() {
    private val base = env.apiBaseUrl
    val uiState: StateFlow<AboutUiState> = lookups.config
        .map { AboutUiState(privacyUrl = LegalUrls.privacy(it.privacyUrl, base), termsUrl = LegalUrls.terms(it.termsUrl, base), lguHotline = it.lguHotline, googleClientId = it.googleClientId) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, AboutUiState(privacyUrl = LegalUrls.privacy(null, base), termsUrl = LegalUrls.terms(null, base)))

    init {
        viewModelScope.launch { lookups.refreshConfig() }
    }
}

@Composable
fun AboutRoute(onBack: () -> Unit, onOpenMapPreview: () -> Unit, onOpenRealtimeTest: () -> Unit, viewModel: AboutViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    AboutScreen(state, onBack, onOpenMapPreview, onOpenRealtimeTest)
}

@Composable
fun AboutScreen(state: AboutUiState, onBack: () -> Unit, onOpenMapPreview: () -> Unit, onOpenRealtimeTest: () -> Unit) {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().background(MabiColors.Background)) {
        ScreenHeader(stringResource(R.string.about_title), onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MabiGoLogoStacked(Modifier.width(180.dp))
            Text(stringResource(R.string.about_version, state.versionName, state.versionCode), style = MaterialTheme.typography.labelMedium, color = MabiColors.Slate)
            Text(stringResource(R.string.about_body), style = MaterialTheme.typography.bodyMedium, color = MabiColors.Ink, textAlign = TextAlign.Center)
            EajAboutCard()
            if (state.privacyUrl != null && state.termsUrl != null) LegalLinks(state.privacyUrl, state.termsUrl)
            state.lguHotline?.let { h -> TextButton(onClick = { dial(context, h) }) { Text(stringResource(R.string.about_lgu_hotline, h)) } }
            if (state.showDevTools) {
                Text(stringResource(R.string.home_dev_tools), style = MaterialTheme.typography.titleSmall, color = MabiColors.Slate)
                MabiButton(stringResource(R.string.home_map_preview), onClick = onOpenMapPreview, style = MabiButtonStyle.Ghost, modifier = Modifier.fillMaxWidth())
                MabiButton(stringResource(R.string.home_realtime_test), onClick = onOpenRealtimeTest, style = MabiButtonStyle.Ghost, modifier = Modifier.fillMaxWidth())
            }
        }
        Box(Modifier.navigationBarsPadding()) { PoweredByEAJ() }
    }
}

@Preview(widthDp = 360, heightDp = 760)
@Composable
private fun AboutPreview() {
    MabiGoTheme { AboutScreen(AboutUiState(privacyUrl = "https://example/privacy"), {}, {}, {}) }
}
