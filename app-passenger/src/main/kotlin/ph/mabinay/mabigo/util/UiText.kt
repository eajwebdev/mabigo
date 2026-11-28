package ph.mabinay.mabigo.util

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import ph.mabinay.mabigo.R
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
            else -> server?.let(UiText::Raw) ?: UiText.Res(R.string.error_generic)
        }
    }
}

/** How the booking screen should react to a failed `POST /rides`. */
sealed interface BookingFailure {
    /** Phone/device blocked: full-screen message with the LGU contact from the server. */
    data class Blocked(val message: UiText) : BookingFailure

    /** One active booking at a time: open that ride instead. */
    data object ActiveRideExists : BookingFailure

    /** Shown under the passenger stepper. */
    data class TooManyPassengers(val message: UiText) : BookingFailure

    data object NoInternet : BookingFailure

    data class Other(val message: UiText) : BookingFailure

    companion object {
        fun from(error: ApiError): BookingFailure = when {
            error is ApiError.Blocked -> Blocked(error.toUiText())
            error == ApiError.Network || error == ApiError.Timeout -> NoInternet
            error.code == ApiErrorCode.ACTIVE_RIDE_EXISTS -> ActiveRideExists
            error.code == ApiErrorCode.TOO_MANY_PASSENGERS ->
                TooManyPassengers(error.fieldErrors["passenger_count"]?.firstOrNull()?.let(UiText::Raw) ?: error.toUiText())
            else -> Other(error.toUiText())
        }
    }
}
