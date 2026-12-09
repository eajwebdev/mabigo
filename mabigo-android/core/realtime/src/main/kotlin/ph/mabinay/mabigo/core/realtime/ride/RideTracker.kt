package ph.mabinay.mabigo.core.realtime.ride

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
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
import ph.mabinay.mabigo.core.realtime.RealtimeConnectionState
import ph.mabinay.mabigo.core.realtime.RealtimeEvent
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

/** Everything the ride screens need to know, from the socket or from polling. */
sealed interface RideUpdate {
    /** Full ride from `GET /rides/{id}` (initial load, polling fallback, periodic refresh). */
    data class Snapshot(val ride: RideDto) : RideUpdate

    /** `RideStatusChanged` on `private-ride.{id}`. */
    data class StatusChanged(val payload: RideStatusChangedPayload) : RideUpdate

    /** `DriverLocationUpdated` on `private-ride.{id}`. */
    data class DriverMoved(val location: DriverLocationPayload) : RideUpdate

    /**
     * `true` = socket connected and channel subscribed; `false` = polling every few seconds.
     * [pollingOnly] = no socket server is configured, so polling is the normal mode (not a fault).
     */
    data class Live(val isLive: Boolean, val pollingOnly: Boolean = false) : RideUpdate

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
 * Asks running trackers to refresh a ride now. The FCM services call [ping] when a push for the
 * ride arrives, the last rung of the fallback ladder (Reverb -> polling -> FCM).
 */
@Singleton
class RideRefreshSignals @Inject constructor() {
    private val _pings = MutableSharedFlow<Long>(extraBufferCapacity = 8, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val pings: SharedFlow<Long> = _pings.asSharedFlow()

    fun ping(rideId: Long) {
        _pings.tryEmit(rideId)
    }
}

/**
 * Follows one ride for the passenger (and the driver's trip screen). Fallback ladder (prompt 09):
 * 1. Reverb: `private-ride.{id}` events while the socket is connected and subscribed.
 * 2. Polling `GET /rides/{id}` every [RideTrackerConfig.pollIntervalMs] while it is not; it switches
 *    back by itself (polling stops) once the socket reconnects and re-subscribes.
 * 3. FCM: a push for the ride ([RideRefreshSignals]) refreshes immediately.
 * While live it still refreshes when the channel has been quiet for [RideTrackerConfig.quietRefreshMs]
 * (the API skips broadcasts for 30 s after Reverb fails) and every [RideTrackerConfig.liveRefreshMs].
 */
interface RideTracker {
    fun track(rideId: Long): Flow<RideUpdate>
}

data class RideTrackerConfig(
    val pollIntervalMs: Long = 5_000,
    val quietRefreshMs: Long = 10_000,
    val liveRefreshMs: Long = 30_000,
)

class DefaultRideTracker(
    private val realtime: RealtimeClient,
    private val fetcher: RideFetcher,
    private val json: Json,
    private val config: RideTrackerConfig,
    private val signals: RideRefreshSignals = RideRefreshSignals(),
) : RideTracker {

    @Inject
    constructor(realtime: RealtimeClient, fetcher: RideFetcher, json: Json, signals: RideRefreshSignals) :
        this(realtime, fetcher, json, RideTrackerConfig(), signals)

    override fun track(rideId: Long): Flow<RideUpdate> = channelFlow {
        val subscribed = MutableStateFlow(false)
        val live = MutableStateFlow(false)
        val sinceRefresh = AtomicLong(0)
        val sinceSocketMessage = AtomicLong(0)

        suspend fun refresh() {
            sinceRefresh.set(0)
            sinceSocketMessage.set(0)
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
                        refresh() // catch up on anything missed while not subscribed
                    }
                    is RealtimeEvent.SubscriptionFailed -> subscribed.value = false
                    is RealtimeEvent.Message -> {
                        sinceSocketMessage.set(0)
                        decode(event)?.let { send(it) } ?: refresh()
                    }
                }
            }
        }

        // A dropped socket loses the subscription; Live again only after the re-subscribe.
        launch { realtime.connectionState.collect { if (!it.isConnected) subscribed.value = false } }

        launch {
            combine(realtime.connectionState, subscribed) { state, sub ->
                (state.isConnected && sub) to (state is RealtimeConnectionState.Unavailable)
            }
                .distinctUntilChanged()
                .collect { (isLive, pollingOnly) ->
                    live.value = isLive
                    send(RideUpdate.Live(isLive, pollingOnly))
                }
        }

        launch { signals.pings.filter { it == rideId }.collect { refresh() } }

        launch {
            while (true) {
                delay(config.pollIntervalMs)
                val quiet = sinceSocketMessage.addAndGet(config.pollIntervalMs) >= config.quietRefreshMs
                val periodic = sinceRefresh.addAndGet(config.pollIntervalMs) >= config.liveRefreshMs
                if (!live.value || quiet || periodic) refresh()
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