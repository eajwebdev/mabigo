package ph.mabinay.mabigo.core.network

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Set when the API answers 426 UPDATE_REQUIRED: this app version may no longer be used.
 * Holds the download link from that answer ("" when it had none). The app then shows the
 * blocking "Update required" screen (see AppUpdateCheck).
 */
@Singleton
class AppUpdateGate @Inject constructor() {
    private val _forcedDownloadUrl = MutableStateFlow<String?>(null)
    val forcedDownloadUrl: StateFlow<String?> = _forcedDownloadUrl.asStateFlow()

    fun onUpdateRequired(downloadUrl: String?) {
        _forcedDownloadUrl.value = downloadUrl.orEmpty()
    }
}
