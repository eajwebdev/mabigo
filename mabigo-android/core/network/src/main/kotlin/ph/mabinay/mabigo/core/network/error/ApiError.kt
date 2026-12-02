package ph.mabinay.mabigo.core.network.error

/**
 * Every failure the app can get from the MabiGo API, keyed by the API's `code` field:
 * `{ "message": "...", "errors": { "field": ["..."] }, "code": "SNAKE_CASE_CODE" }`.
 *
 * Unknown codes are kept in [Unknown] so newer servers never crash older apps.
 */
sealed interface ApiError {
    /** API error code (or a local code for [Network] / [Timeout] / [Unknown]). */
    val code: String

    /** Server-provided message, already user friendly (may be null). */
    val message: String?

    /** HTTP status, null for failures without a response. */
    val httpStatus: Int?

    /** Field validation errors (only filled for [ValidationFailed]). */
    val fieldErrors: Map<String, List<String>> get() = emptyMap()

    data class ValidationFailed(
        override val message: String?,
        override val fieldErrors: Map<String, List<String>>,
        override val httpStatus: Int? = 422,
    ) : ApiError {
        override val code get() = ApiErrorCode.VALIDATION_FAILED

        fun firstErrorFor(field: String): String? = fieldErrors[field]?.firstOrNull()
    }

    data class Unauthenticated(override val message: String?, override val httpStatus: Int? = 401) : ApiError {
        override val code get() = ApiErrorCode.UNAUTHENTICATED
    }

    data class Forbidden(override val message: String?, override val httpStatus: Int? = 403) : ApiError {
        override val code get() = ApiErrorCode.FORBIDDEN
    }

    data class NotFound(override val message: String?, override val httpStatus: Int? = 404) : ApiError {
        override val code get() = ApiErrorCode.NOT_FOUND
    }

    data class MethodNotAllowed(override val message: String?, override val httpStatus: Int? = 405) : ApiError {
        override val code get() = ApiErrorCode.METHOD_NOT_ALLOWED
    }

    data class TooManyRequests(
        override val message: String?,
        /** From the `Retry-After` header when present. */
        val retryAfterSeconds: Long?,
        override val httpStatus: Int? = 429,
    ) : ApiError {
        override val code get() = ApiErrorCode.TOO_MANY_REQUESTS
    }

    data class ServerError(override val message: String?, override val httpStatus: Int? = 500) : ApiError {
        override val code get() = ApiErrorCode.SERVER_ERROR
    }

    /** Phone / device blocked (no-shows or admin). Show the LGU contact. */
    data class Blocked(override val message: String?, override val httpStatus: Int? = 403) : ApiError {
        override val code get() = ApiErrorCode.BLOCKED
    }

    /** LGU turned on `require_passenger_otp`, or driver login needs the SMS code. */
    data class OtpRequired(override val message: String?, override val httpStatus: Int? = 403) : ApiError {
        override val code get() = ApiErrorCode.OTP_REQUIRED
    }

    /** Driver not (yet) approved by the admin. */
    data class NotApproved(override val message: String?, override val httpStatus: Int? = 403) : ApiError {
        override val code get() = ApiErrorCode.NOT_APPROVED
    }

    /** Driver suspended (admin action or expired license). */
    data class Suspended(override val message: String?, override val httpStatus: Int? = 403) : ApiError {
        override val code get() = ApiErrorCode.SUSPENDED
    }

    /** Another driver accepted the ride first. */
    data class AlreadyTaken(override val message: String?, override val httpStatus: Int? = 409) : ApiError {
        override val code get() = ApiErrorCode.ALREADY_TAKEN
    }

    /** Ride status change not allowed from the current status. */
    data class InvalidTransition(override val message: String?, override val httpStatus: Int? = 409) : ApiError {
        override val code get() = ApiErrorCode.INVALID_TRANSITION
    }

    /** A code this app version does not know yet, or an unparseable response. */
    data class Unknown(
        override val code: String,
        override val message: String?,
        override val httpStatus: Int?,
        override val fieldErrors: Map<String, List<String>> = emptyMap(),
    ) : ApiError

    /** No connection / DNS / connection refused. Show the "No internet" banner with retry. */
    data object Network : ApiError {
        override val code get() = ApiErrorCode.LOCAL_NETWORK
        override val message: String? get() = null
        override val httpStatus: Int? get() = null
    }

    /** Request took longer than the 15 s timeout. */
    data object Timeout : ApiError {
        override val code get() = ApiErrorCode.LOCAL_TIMEOUT
        override val message: String? get() = null
        override val httpStatus: Int? get() = null
    }
}

object ApiErrorCode {
    const val VALIDATION_FAILED = "VALIDATION_FAILED"
    const val UNAUTHENTICATED = "UNAUTHENTICATED"
    const val FORBIDDEN = "FORBIDDEN"
    const val NOT_FOUND = "NOT_FOUND"
    const val METHOD_NOT_ALLOWED = "METHOD_NOT_ALLOWED"
    const val TOO_MANY_REQUESTS = "TOO_MANY_REQUESTS"
    const val SERVER_ERROR = "SERVER_ERROR"
    const val BLOCKED = "BLOCKED"
    const val OTP_REQUIRED = "OTP_REQUIRED"
    const val NOT_APPROVED = "NOT_APPROVED"
    const val SUSPENDED = "SUSPENDED"
    const val ALREADY_TAKEN = "ALREADY_TAKEN"
    const val INVALID_TRANSITION = "INVALID_TRANSITION"

    // Booking / rides (kept as ApiError.Unknown(code) with fieldErrors)
    const val ACTIVE_RIDE_EXISTS = "ACTIVE_RIDE_EXISTS"
    const val TOO_MANY_PASSENGERS = "TOO_MANY_PASSENGERS"
    const val OUTSIDE_SERVICE_AREA = "OUTSIDE_SERVICE_AREA"
    const val TOO_MANY_BOOKINGS = "TOO_MANY_BOOKINGS"
    const val NOT_RIDE_PARTY = "NOT_RIDE_PARTY"
    const val NOT_COMPLETED = "NOT_COMPLETED"
    const val ALREADY_RATED = "ALREADY_RATED"

    // Guest OTP (only when require_passenger_otp is on)
    const val GOOGLE_TOKEN_INVALID = "GOOGLE_TOKEN_INVALID"
    const val OTP_NOT_REQUIRED = "OTP_NOT_REQUIRED"
    const val OTP_RATE_LIMITED = "OTP_RATE_LIMITED"
    const val OTP_INVALID = "OTP_INVALID"
    const val OTP_EXPIRED = "OTP_EXPIRED"
    const val OTP_TOO_MANY_ATTEMPTS = "OTP_TOO_MANY_ATTEMPTS"

    // Local (never sent by the server)
    const val LOCAL_NETWORK = "LOCAL_NETWORK"
    const val LOCAL_TIMEOUT = "LOCAL_TIMEOUT"
    const val LOCAL_PARSE_ERROR = "LOCAL_PARSE_ERROR"
    const val LOCAL_UNKNOWN = "LOCAL_UNKNOWN"
}
