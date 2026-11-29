package ph.mabinay.mabigo.core.network.error

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.io.IOException
import java.io.InterruptedIOException
import java.net.SocketTimeoutException

/** Wire format of every API error. */
@Serializable
data class ApiErrorBody(
    @SerialName("message") val message: String? = null,
    @SerialName("errors") val errors: Map<String, List<String>>? = null,
    @SerialName("code") val code: String? = null,
)

/** Turns HTTP responses / exceptions into [ApiError]. Pure Kotlin, unit tested. */
object ApiErrorMapper {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
    }

    fun fromHttp(httpStatus: Int, rawBody: String?, retryAfterHeader: String? = null): ApiError {
        val body = rawBody?.takeIf { it.isNotBlank() }?.let {
            try {
                json.decodeFromString(ApiErrorBody.serializer(), it)
            } catch (_: SerializationException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }
        }
        val message = body?.message
        val fields = body?.errors.orEmpty()
        val code = body?.code?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }
            ?: codeForStatus(httpStatus)
        val retryAfter = retryAfterHeader?.trim()?.toLongOrNull()

        return when (code) {
            ApiErrorCode.VALIDATION_FAILED -> ApiError.ValidationFailed(message, fields, httpStatus)
            ApiErrorCode.UNAUTHENTICATED -> ApiError.Unauthenticated(message, httpStatus)
            ApiErrorCode.FORBIDDEN -> ApiError.Forbidden(message, httpStatus)
            ApiErrorCode.NOT_FOUND -> ApiError.NotFound(message, httpStatus)
            ApiErrorCode.METHOD_NOT_ALLOWED -> ApiError.MethodNotAllowed(message, httpStatus)
            ApiErrorCode.TOO_MANY_REQUESTS -> ApiError.TooManyRequests(message, retryAfter, httpStatus)
            ApiErrorCode.SERVER_ERROR -> ApiError.ServerError(message, httpStatus)
            ApiErrorCode.BLOCKED -> ApiError.Blocked(message, httpStatus)
            ApiErrorCode.OTP_REQUIRED -> ApiError.OtpRequired(message, httpStatus)
            ApiErrorCode.NOT_APPROVED -> ApiError.NotApproved(message, httpStatus)
            ApiErrorCode.SUSPENDED -> ApiError.Suspended(message, httpStatus)
            ApiErrorCode.ALREADY_TAKEN -> ApiError.AlreadyTaken(message, httpStatus)
            ApiErrorCode.INVALID_TRANSITION -> ApiError.InvalidTransition(message, httpStatus)
            else -> ApiError.Unknown(code, message, httpStatus, fields)
        }
    }

    /** Fallback when the body has no `code` (proxy error pages, old servers). */
    internal fun codeForStatus(httpStatus: Int): String = when (httpStatus) {
        401 -> ApiErrorCode.UNAUTHENTICATED
        403 -> ApiErrorCode.FORBIDDEN
        404 -> ApiErrorCode.NOT_FOUND
        405 -> ApiErrorCode.METHOD_NOT_ALLOWED
        422 -> ApiErrorCode.VALIDATION_FAILED
        429 -> ApiErrorCode.TOO_MANY_REQUESTS
        in 500..599 -> ApiErrorCode.SERVER_ERROR
        else -> "HTTP_$httpStatus"
    }

    fun fromThrowable(t: Throwable): ApiError = when (t) {
        is HttpException -> {
            val response = t.response()
            val raw = try {
                response?.errorBody()?.string()
            } catch (_: IOException) {
                null
            }
            fromHttp(t.code(), raw, response?.headers()?.get("Retry-After"))
        }
        is SocketTimeoutException -> ApiError.Timeout
        // OkHttp's call timeout surfaces as InterruptedIOException("timeout").
        is InterruptedIOException -> if (t.message?.contains("timeout", ignoreCase = true) == true) ApiError.Timeout else ApiError.Network
        is IOException -> ApiError.Network
        is SerializationException, is IllegalArgumentException ->
            ApiError.Unknown(ApiErrorCode.LOCAL_PARSE_ERROR, t.message, null)
        else -> ApiError.Unknown(ApiErrorCode.LOCAL_UNKNOWN, t.message, null)
    }
}
