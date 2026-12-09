package ph.mabinay.mabigo.core.network.interceptor

import android.os.Build
import okhttp3.Interceptor
import okhttp3.Response
import ph.mabinay.mabigo.core.datastore.TokenStore
import ph.mabinay.mabigo.core.model.MabiGoEnvironment
import ph.mabinay.mabigo.core.network.AppUpdateGate
import ph.mabinay.mabigo.core.network.AuthEvents
import java.io.IOException
import javax.inject.Inject

/** Adds `Authorization: Bearer <sanctum token>` when the app has a token. */
class AuthInterceptor @Inject constructor(
    private val tokenStore: TokenStore,
    private val authEvents: AuthEvents,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val request = if (original.header(HEADER_AUTH) == null && original.header(NO_AUTH) == null) {
            val token = tokenStore.currentToken()
            if (token.isNullOrBlank()) original else original.newBuilder().header(HEADER_AUTH, "Bearer $token").build()
        } else {
            original.newBuilder().removeHeader(NO_AUTH).build()
        }
        val response = chain.proceed(request)
        if (response.code == 401 && request.header(HEADER_AUTH) != null) {
            authEvents.notifyUnauthorized()
        }
        return response
    }

    companion object {
        const val HEADER_AUTH = "Authorization"

        /** Add `@Headers("No-Auth: true")` to a Retrofit method to skip the bearer token. */
        const val NO_AUTH = "No-Auth"
    }
}

/** JSON accept header + an identifying User-Agent (handy in Laravel logs). */
class DefaultHeadersInterceptor @Inject constructor(
    private val env: MabiGoEnvironment,
) : Interceptor {
    private val userAgent =
        "MabiGo-${env.app.wireName}/${env.versionName} (${env.versionCode}; Android ${Build.VERSION.RELEASE}; API ${Build.VERSION.SDK_INT})"

    override fun intercept(chain: Interceptor.Chain): Response = chain.proceed(
        chain.request().newBuilder()
            .header("Accept", "application/json")
            .header("User-Agent", userAgent)
            .header("X-MabiGo-App", env.app.wireName)
            // The server answers 426 UPDATE_REQUIRED when this version is too old (Admin > App Updates).
            .header("X-MabiGo-Version-Code", env.versionCode.toString())
            .build(),
    )
}

/** Turns a 426 UPDATE_REQUIRED answer into the app-wide "Update required" screen. */
class UpdateRequiredInterceptor @Inject constructor(
    private val gate: AppUpdateGate,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val response = chain.proceed(chain.request())
        if (response.code == 426) {
            val body = runCatching { response.peekBody(8_192).string() }.getOrDefault("")
            val url = DOWNLOAD_URL.find(body)?.groupValues?.get(1)?.replace("\\/", "/")
            gate.onUpdateRequired(url)
        }
        return response
    }

    private companion object {
        val DOWNLOAD_URL = Regex(""""download_url"\s*:\s*"([^"]+)"""")
    }
}

/**
 * Retries idempotent requests (GET / HEAD) on connection failures and 502/503/504,
 * with a short backoff. Non-idempotent requests (POST booking, accept, ...) are never retried.
 */
class IdempotentRetryInterceptor(
    private val maxRetries: Int = 2,
    private val baseDelayMs: Long = 500,
    private val sleeper: (Long) -> Unit = { Thread.sleep(it) },
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (request.method != "GET" && request.method != "HEAD") return chain.proceed(request)

        var attempt = 0
        while (true) {
            val response: Response? = try {
                chain.proceed(request)
            } catch (e: IOException) {
                if (attempt >= maxRetries || chain.call().isCanceled()) throw e
                null
            }
            if (response != null) {
                if (response.code !in RETRYABLE_STATUS || attempt >= maxRetries) return response
                response.close()
            }
            attempt++
            sleeper(baseDelayMs * (1L shl (attempt - 1)))
        }
    }

    companion object {
        val RETRYABLE_STATUS = setOf(502, 503, 504)
    }
}
