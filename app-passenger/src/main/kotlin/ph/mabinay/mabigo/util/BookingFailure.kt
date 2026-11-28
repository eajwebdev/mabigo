package ph.mabinay.mabigo.util

import ph.mabinay.mabigo.core.network.error.ApiError
import ph.mabinay.mabigo.core.network.error.ApiErrorCode
import ph.mabinay.mabigo.core.ui.UiText
import ph.mabinay.mabigo.core.ui.toUiText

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
