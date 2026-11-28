package ph.mabinay.mabigo.core.network

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.SerializationException
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ph.mabinay.mabigo.core.network.error.ApiError
import ph.mabinay.mabigo.core.network.error.ApiErrorCode
import ph.mabinay.mabigo.core.network.error.ApiErrorMapper
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class ApiErrorMapperTest {

    private fun body(code: String?, message: String = "msg") =
        """{"message":"$message","errors":{},"code":${code?.let { "\"$it\"" } ?: "null"}}"""

    @Test
    fun `every known API code maps to its own variant`() {
        val expected = mapOf(
            "VALIDATION_FAILED" to ApiError.ValidationFailed::class,
            "UNAUTHENTICATED" to ApiError.Unauthenticated::class,
            "FORBIDDEN" to ApiError.Forbidden::class,
            "NOT_FOUND" to ApiError.NotFound::class,
            "METHOD_NOT_ALLOWED" to ApiError.MethodNotAllowed::class,
            "TOO_MANY_REQUESTS" to ApiError.TooManyRequests::class,
            "SERVER_ERROR" to ApiError.ServerError::class,
            "BLOCKED" to ApiError.Blocked::class,
            "OTP_REQUIRED" to ApiError.OtpRequired::class,
            "NOT_APPROVED" to ApiError.NotApproved::class,
            "SUSPENDED" to ApiError.Suspended::class,
            "ALREADY_TAKEN" to ApiError.AlreadyTaken::class,
            "INVALID_TRANSITION" to ApiError.InvalidTransition::class,
        )
        expected.forEach { (code, type) ->
            val error = ApiErrorMapper.fromHttp(400, body(code))
            assertEquals(code, type, error::class)
            assertEquals(code, error.code)
            assertEquals("msg", error.message)
        }
    }

    @Test
    fun `validation errors keep field messages`() {
        val raw = """{"message":"The given data was invalid.","errors":{"mobile":["The mobile field is required."]},"code":"VALIDATION_FAILED"}"""
        val error = ApiErrorMapper.fromHttp(422, raw) as ApiError.ValidationFailed
        assertEquals("The mobile field is required.", error.firstErrorFor("mobile"))
        assertEquals(422, error.httpStatus)
    }

    @Test
    fun `unknown code is preserved`() {
        val error = ApiErrorMapper.fromHttp(409, body("RIDE_ON_FIRE"))
        assertTrue(error is ApiError.Unknown)
        assertEquals("RIDE_ON_FIRE", error.code)
        assertEquals(409, error.httpStatus)
    }

    @Test
    fun `missing code falls back to http status`() {
        assertTrue(ApiErrorMapper.fromHttp(401, "{\"message\":\"Unauthenticated.\"}") is ApiError.Unauthenticated)
        assertTrue(ApiErrorMapper.fromHttp(503, "<html>Bad gateway</html>") is ApiError.ServerError)
        assertTrue(ApiErrorMapper.fromHttp(404, null) is ApiError.NotFound)
        assertEquals("HTTP_418", ApiErrorMapper.fromHttp(418, "").code)
    }

    @Test
    fun `retry after header is parsed for 429`() {
        val error = ApiErrorMapper.fromHttp(429, body("TOO_MANY_REQUESTS"), retryAfterHeader = "42")
        assertEquals(42L, (error as ApiError.TooManyRequests).retryAfterSeconds)
        assertNull((ApiErrorMapper.fromHttp(429, null, "soon") as ApiError.TooManyRequests).retryAfterSeconds)
    }

    @Test
    fun `exceptions map to network and timeout`() {
        assertEquals(ApiError.Timeout, ApiErrorMapper.fromThrowable(SocketTimeoutException()))
        assertEquals(ApiError.Timeout, ApiErrorMapper.fromThrowable(InterruptedIOException("timeout")))
        assertEquals(ApiError.Network, ApiErrorMapper.fromThrowable(UnknownHostException("api")))
        assertEquals(ApiError.Network, ApiErrorMapper.fromThrowable(ConnectException()))
        assertEquals(ApiError.Network, ApiErrorMapper.fromThrowable(IOException()))
        assertEquals(ApiErrorCode.LOCAL_PARSE_ERROR, ApiErrorMapper.fromThrowable(SerializationException("x")).code)
    }

    @Test
    fun `retrofit http exception is read from the error body`() {
        val response = Response.error<Unit>(403, body("NOT_APPROVED", "Wait for approval").toResponseBody())
        val error = ApiErrorMapper.fromThrowable(HttpException(response))
        assertTrue(error is ApiError.NotApproved)
        assertEquals("Wait for approval", error.message)
        assertEquals(403, error.httpStatus)
    }

    @Test
    fun `safeApiCall wraps failures`() = runTest {
        val result = safeApiCall<String> { throw UnknownHostException() }
        assertEquals(ApiResult.Failure(ApiError.Network), result)
        assertEquals(ApiResult.Success("ok"), safeApiCall { "ok" })
    }
}
