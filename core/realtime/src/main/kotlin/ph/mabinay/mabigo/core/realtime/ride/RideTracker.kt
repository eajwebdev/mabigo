package ph.mabinay.mabigo.core.realtime.ride

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import ph.mabinay.mabigo.core.network.ApiResult
import ph.mabinay.mabigo.core.network.MabiGoApi
import ph.mabinay.mabigo.core.network.error.ApiError
import ph.mabinay.mabigo.core.network.model.DriverLocationPayload
import ph.mabinay.mabigo.core.network.model.RideDto
import ph.mabinay.mabigo.core.network.model.RideEvents
import ph.mabinay.mabigo.core.network.model.RideStatusChangedPayload
import ph.mabinay.mabigo.core.network.safeApiCall
import ph.mabinay.mabigo.core.realtime.RealtimeChannels
import ph.mabinay.mabigo.core.realtime.RealtimeClient
import ph.mabinay.mabigo.core.realtime.RealtimeEvent
import javax.inject.Inject

/** Everything the ride screens need to know, from the socket or from polling. */
sealed interface RideUpdate {
    /** Full ride from `GET /rides/{id}` (initial load, polling fallback, periodic refresh). */
    data class Snapshot(val ride: RideDto) : RideUpdate

    /** `RideStatusChanged` on `private-ride.{id}`. */
    data class StatusChanged(val payload: RideStatusChangedPayload) : RideUpdate

    /** `DriverLocationUpdated` on `private-ride.{id}`. */
    data class DriverMoved(val location: DriverLocationPayload) : RideUpdate

    /** `true` = socket connected and channel subscribed; `false` = polling every few seconds. */
    data class Live(val isLive: Boolean) : RideUpdate

    data class FetchFailed(val error: ApiError) : RideUpdate
}

/** Loads one ride. Separate from MabiGoApi so tests can fake it. */
fun interface RideFetcher {
    suspend fun fetch(rideId: Long): ApiResult<RideDto>
}

class ApiRideFetcher @Inject constructor(private val api: MabiGoApi) : RideFetcher {
    override suspend fun fetch(rideId: Long): ApiResult<RideDto> = safeApiCall { api.ride(rideId).data }
}

/**
 * Follows one ride for the passenger (and the driver's trip screen):
 * subscribes to `private-ride.{id}` and falls back to polling `GET /rides/{id}` every
 * [RideTrackerConfig.pollIntervalMs] while the socket is down. While live it still refreshes
 * every [RideTrackerConfig.liveRefreshMs] (ETA, missed events).
 */
interface RideTracker {
    fun track(rideId: Long): Flow<RideUpdate>
}

data class RideTrackerConfig(
    val pollIntervalMs: Long = 5_000,
    val liveRefreshMs: Long = 30_000,
)

class DefaultRideTracker(
    private val realtime: RealtimeClient,
    private val fetcher: RideFetcher,
    private val json: Json,
    private val config: RideTrackerConfig,
) : RideTracker {

    @Inject
    constructor(realtime: RealtimeClient, fetcher: RideFetcher, json: Json) :
        this(realtime, fetcher, json, RideTrackerConfig())

    override fun track(rideId: Long): Flow<RideUpdate> = channelFlow {
        val subscribed = MutableStateFlow(false)
        val live = MutableStateFlow(false)

        suspend fun refresh() {
            when (val r = fetcher.fetch(rideId)) {
                is ApiResult.Success -> send(RideUpdate.Snapshot(r.data))
                is ApiResult.Failure -> send(RideUpdate.FetchFailed(r.error))
            }
        }

        realtime.connect()
        refresh()

        launch {
            realtime.channel(RealtimeChannels.ride(rideId)).collect { event ->
                when (event) {
                    is RealtimeEvent.Subscribed -> {
                        subscribed.value = true
                        refresh() // catch up on anything missed before the subscription
                    }
                    is RealtimeEvent.SubscriptionFailed -> subscribed.value = false
                    is RealtimeEvent.Message -> decode(event)?.let { send(it) } ?: refresh()
                }
            }
        }

        launch {
            combine(realtime.connectionState, subscribed) { state, sub -> state.isConnected && sub }
                .distinctUntilChanged()
                .collect { isLive ->
                    live.value = isLive
                    send(RideUpdate.Live(isLive))
                }
        }

        launch {
            var sinceRefresh = 0L
            while (true) {
                delay(config.pollIntervalMs)
                sinceRefresh += config.pollIntervalMs
                if (!live.value || sinceRefresh >= config.liveRefreshMs) {
                    sinceRefresh = 0
                    refresh()
                }
            }
        }

        awaitClose { }
    }

    private fun decode(event: RealtimeEvent.Message): RideUpdate? = try {
        when (event.name) {
            RideEvents.STATUS_CHANGED -> RideUpdate.StatusChanged(json.decodeFromString(RideStatusChangedPayload.serializer(), event.data))
            RideEvents.DRIVER_LOCATION -> RideUpdate.DriverMoved(json.decodeFromString(DriverLocationPayload.serializer(), event.data))
            else -> null
        }
    } catch (_: IllegalArgumentException) {
        null
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RideTrackerModule {
    @Binds
    abstract fun bindRideTracker(impl: DefaultRideTracker): RideTracker

    @Binds
    abstract fun bindRideFetcher(impl: ApiRideFetcher): RideFetcher
}
