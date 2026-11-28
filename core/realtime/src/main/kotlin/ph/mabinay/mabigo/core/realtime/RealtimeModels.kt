package ph.mabinay.mabigo.core.realtime

import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.json.Json

/** Socket connection state. Features fall back to polling while not [Connected]. */
sealed interface RealtimeConnectionState {
    /** [RealtimeClient.connect] not called yet, or [RealtimeClient.disconnect] was called. */
    data object Idle : RealtimeConnectionState

    data object Connecting : RealtimeConnectionState

    data class Connected(val socketId: String?) : RealtimeConnectionState

    /** Lost the connection; next attempt in [retryInMs]. */
    data class Reconnecting(val attempt: Int, val retryInMs: Long, val lastError: String?) : RealtimeConnectionState

    /** Not configured (missing REVERB_APP_KEY) or permanently failed. */
    data class Unavailable(val reason: String) : RealtimeConnectionState

    val isConnected: Boolean get() = this is Connected
}

/** Everything that happens on a subscribed channel. */
sealed interface RealtimeEvent {
    val channel: String

    /** A broadcast event, e.g. Laravel `RideAccepted` (name = broadcastAs() or the class name). */
    data class Message(
        override val channel: String,
        val name: String,
        /** Raw JSON payload as sent by Laravel. Decode with [decode]. */
        val data: String,
    ) : RealtimeEvent {
        fun <T> decode(json: Json, deserializer: DeserializationStrategy<T>): T =
            json.decodeFromString(deserializer, data)
    }

    data class Subscribed(override val channel: String) : RealtimeEvent

    /** Private channel auth was refused (403) or failed (network). */
    data class SubscriptionFailed(override val channel: String, val reason: String?) : RealtimeEvent
}

/** Channel names used by mabigo-api (routes/channels.php). Locations never go on public channels. */
object RealtimeChannels {
    fun driver(driverId: Long) = "private-driver.$driverId"

    fun ride(rideId: Long) = "private-ride.$rideId"

    const val ADMIN = "private-admin"

    /** Public, DEBUG-ONLY smoke-test channel for the Realtime test screen. Never send user data here. */
    const val SMOKE_TEST = "mabigo-smoke-test"

    fun isPrivate(channel: String) = channel.startsWith("private-") || channel.startsWith("presence-")
}
