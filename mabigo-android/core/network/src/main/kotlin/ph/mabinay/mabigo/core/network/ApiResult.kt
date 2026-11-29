package ph.mabinay.mabigo.core.network

import ph.mabinay.mabigo.core.network.error.ApiError
import ph.mabinay.mabigo.core.network.error.ApiErrorMapper
import kotlin.coroutines.cancellation.CancellationException

/** Result of an API call: either data or a typed [ApiError]. Never throws (except cancellation). */
sealed interface ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>
    data class Failure(val error: ApiError) : ApiResult<Nothing>
}

/**
 * Runs a Retrofit call and maps every failure to [ApiError]:
 * ```
 * when (val r = safeApiCall { api.health() }) {
 *     is ApiResult.Success -> r.data
 *     is ApiResult.Failure -> show(r.error)
 * }
 * ```
 */
suspend inline fun <T> safeApiCall(crossinline block: suspend () -> T): ApiResult<T> = try {
    ApiResult.Success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Throwable) {
    ApiResult.Failure(ApiErrorMapper.fromThrowable(e))
}

inline fun <T, R> ApiResult<T>.map(transform: (T) -> R): ApiResult<R> = when (this) {
    is ApiResult.Success -> ApiResult.Success(transform(data))
    is ApiResult.Failure -> this
}

inline fun <T> ApiResult<T>.onSuccess(action: (T) -> Unit): ApiResult<T> = also {
    if (it is ApiResult.Success) action(it.data)
}

inline fun <T> ApiResult<T>.onFailure(action: (ApiError) -> Unit): ApiResult<T> = also {
    if (it is ApiResult.Failure) action(it.error)
}

fun <T> ApiResult<T>.getOrNull(): T? = (this as? ApiResult.Success)?.data
