package ph.mabinay.mabigo.core.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import ph.mabinay.mabigo.core.network.error.ApiError
import ph.mabinay.mabigo.core.network.error.ApiErrorCode

/** Text for the UI that is either a string resource or a server message. */
sealed interface UiText {
    data class Res(@StringRes val id: Int, val args: List<Any> = emptyList()) : UiText
    data class Raw(val text: String) : UiText

    @Composable
    fun asString(): String = when (this) {
        is Res -> stringResource(id, *args.toTypedArray())
        is Raw -> text
    }
}

/** Server messages are already written for the passenger (e.g. BLOCKED includes the LGU contact). */
fun ApiError.toUiText(): UiText {
    val server = message?.takeIf { it.isNotBlank() }
    return when (this) {
        ApiError.Network -> UiText.Res(R.string.error_no_internet)
        ApiError.Timeout -> UiText.Res(R.string.error_timeout)
        is ApiError.Blocked -> server?.let(UiText::Raw) ?: UiText.Res(R.string.error_blocked)
        is ApiError.ValidationFailed -> fieldErrors.values.flatten().firstOrNull()?.let(UiText::Raw)
            ?: server?.let(UiText::Raw) ?: UiText.Res(R.string.error_generic)
        is ApiError.TooManyRequests -> UiText.Res(R.string.error_too_many_requests)
        is ApiError.ServerError -> UiText.Res(R.string.error_server)
        is ApiError.Unauthenticated -> UiText.Res(R.string.error_session)
        else -> when (code) {
            ApiErrorCode.ACTIVE_RIDE_EXISTS -> UiText.Res(R.string.error_active_ride)
            ApiErrorCode.TOO_MANY_BOOKINGS -> UiText.Res(R.string.error_too_many_bookings)
            ApiErrorCode.OUTSIDE_SERVICE_AREA -> UiText.Res(R.string.error_outside_area)
            // Broken or unexpected answer (often a cut connection): the technical text helps nobody.
            ApiErrorCode.LOCAL_PARSE_ERROR, ApiErrorCode.LOCAL_UNKNOWN -> UiText.Res(R.string.error_generic)
            else -> server?.let(UiText::Raw) ?: UiText.Res(R.string.error_generic)
        }
    }
}
