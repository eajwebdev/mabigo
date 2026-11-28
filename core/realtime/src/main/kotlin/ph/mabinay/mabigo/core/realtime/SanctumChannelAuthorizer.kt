package ph.mabinay.mabigo.core.realtime

import com.pusher.client.ChannelAuthorizer
import com.pusher.client.AuthorizationFailureException
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import ph.mabinay.mabigo.core.model.MabiGoEnvironment
import java.io.IOException
import javax.inject.Inject

/**
 * Authorizes private channels against Laravel's `POST /api/v1/broadcasting/auth`
 * (standard Pusher form fields `socket_id` + `channel_name`). The shared OkHttpClient adds
 * `Authorization: Bearer <sanctum token>` through the AuthInterceptor.
 * Called by pusher-java-client on its own thread, so blocking is fine.
 */
class SanctumChannelAuthorizer @Inject constructor(
    private val okHttpClient: OkHttpClient,
    env: MabiGoEnvironment,
) : ChannelAuthorizer {

    private val authUrl = env.apiBaseUrl + "broadcasting/auth"

    override fun authorize(channelName: String, socketId: String): String {
        val request = Request.Builder()
            .url(authUrl)
            .post(
                FormBody.Builder()
                    .add("socket_id", socketId)
                    .add("channel_name", channelName)
                    .build(),
            )
            .build()
        try {
            okHttpClient.newCall(request).execute().use { response ->
                val body = response.body.string()
                if (!response.isSuccessful) {
                    throw AuthorizationFailureException("Channel auth failed (HTTP ${response.code}) for $channelName")
                }
                return body
            }
        } catch (e: IOException) {
            throw AuthorizationFailureException(e)
        }
    }
}
