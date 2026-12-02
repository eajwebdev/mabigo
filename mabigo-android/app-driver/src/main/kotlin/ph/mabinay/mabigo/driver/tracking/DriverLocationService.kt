package ph.mabinay.mabigo.driver.tracking

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import ph.mabinay.mabigo.core.location.LocationClient
import ph.mabinay.mabigo.core.model.DriverStatus
import ph.mabinay.mabigo.core.model.LocationFix
import ph.mabinay.mabigo.core.network.ApiResult
import ph.mabinay.mabigo.core.realtime.RealtimeClient
import ph.mabinay.mabigo.driver.data.Availability
import ph.mabinay.mabigo.driver.data.DriverAccount
import ph.mabinay.mabigo.driver.data.DriverEvent
import ph.mabinay.mabigo.driver.data.DriverEventSource
import ph.mabinay.mabigo.driver.data.DriverRides
import ph.mabinay.mabigo.driver.data.OfferDto
import javax.inject.Inject

/**
 * Tracks an approved driver while online (brief 3.3, prompt 08):
 * foreground service of type location with a permanent notification, GPS points into Room
 * first, then batches to the API; listens for offers on private-driver.{id}.
 * Started ONLY from the visible "Go Online" tap; stops completely when going offline.
 */
@AndroidEntryPoint
class DriverLocationService : Service() {
    @Inject lateinit var location: LocationClient
    @Inject lateinit var queue: LocationQueue
    @Inject lateinit var batchApi: LocationBatchApi
    @Inject lateinit var availability: Availability
    @Inject lateinit var account: DriverAccount
    @Inject lateinit var events: DriverEventSource
    @Inject lateinit var offers: OfferStore
    @Inject lateinit var tracking: TrackingStateStore
    @Inject lateinit var onlineMode: OnlineModeStore
    @Inject lateinit var realtime: RealtimeClient
    @Inject lateinit var rides: DriverRides

    private var scope: CoroutineScope? = null
    @Volatile private var lastFix: LocationFix? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_GO_OFFLINE) {
            goOffline()
            return START_NOT_STICKY
        }
        startForegroundCompat(this)
        if (scope == null) startTracking()
        return START_STICKY
    }

    private fun startTracking() {
        val s = CoroutineScope(SupervisorJob() + Dispatchers.IO).also { scope = it }
        tracking.update { it.copy(running = true, stopReason = null) }

        // GPS -> Room. Re-subscribes when the API switches idle <-> trip intervals.
        s.launch {
            tracking.state.map { it.spec to it.onRide }.distinctUntilChanged().collectLatest { (spec, onRide) ->
                // On a trip take every fix and filter here: a driver who waits in place still reports now and then,
                // so the passenger does not see "last updated" warnings (a dead GPS still shows as stale).
                var queued: LocationFix? = null
                location.locationUpdates(spec.intervalMs, if (onRide) 0f else spec.minDistanceM).catch { }.collect { fix ->
                    lastFix = fix
                    if (!onRide || StillFilter.shouldSend(queued, fix, spec.minDistanceM)) {
                        queued = fix
                        queue.add(fix, tracking.state.value.activeRideId)
                    }
                }
            }
        }
        s.launch { queue.count().collect { n -> tracking.update { it.copy(queued = n) } } }
        s.launch { senderLoop() }
        s.launch {
            val driverId = account.self.value?.id ?: (account.refresh() as? ApiResult.Success)?.data?.id ?: return@launch
            events.events(driverId).collect(::onEvent)
        }
        // Socket down (or just back): poll for offers every 5 s so none are missed.
        s.launch {
            OfferFallbackPoller(
                connection = realtime.connectionState,
                fetch = rides::currentOffer,
                isIdle = { !tracking.state.value.onRide },
                onOffer = ::showOffer,
                onContact = { tracking.update { it.copy(lastContactAtMillis = System.currentTimeMillis()) } },
            ).run()
        }
    }

    /** Shows (and rings for) an offer once, whether it came from Reverb or from polling. */
    private fun showOffer(offer: OfferDto) {
        if (offers.current.value?.offer?.rideId == offer.rideId) return
        offers.show(offer)
        OfferAlerts.alert(this, offer)
    }

    private suspend fun kotlinx.coroutines.CoroutineScope.senderLoop() {
        val sender = LocationSender(queue, batchApi)
        var lastContact = System.currentTimeMillis()
        while (isActive) {
            val wait = when (val o = sender.sendOnce()) {
                is LocationSender.Outcome.Sent -> {
                    val r = o.response
                    lastContact = System.currentTimeMillis()
                    tracking.update {
                        it.copy(spec = TrackingSpec.from(r), onRide = r.onRide, activeRideId = r.activeRideId, lastSentAtMillis = lastContact, lastContactAtMillis = lastContact)
                    }
                    // Server marked us offline (3 min silence, admin): we are still in online mode.
                    if (!r.isOnline && onlineMode.current()) availability.goOnline(lastFix)
                    sendIntervalMs(r.onRide)
                }
                LocationSender.Outcome.Empty -> {
                    // Standing still produces no points: keep the server's "last seen" fresh.
                    if (System.currentTimeMillis() - lastContact > HEARTBEAT_MS) {
                        when (val h = availability.goOnline(lastFix)) {
                            is ApiResult.Success -> {
                                lastContact = System.currentTimeMillis()
                                tracking.update { it.copy(lastContactAtMillis = lastContact) }
                            }
                            is ApiResult.Failure -> h.error.stopReason()?.let { stopFor(it); return }
                        }
                    }
                    sendIntervalMs(tracking.state.value.onRide)
                }
                is LocationSender.Outcome.Failed -> maxOf(o.retryInMs, sendIntervalMs(tracking.state.value.onRide))
                is LocationSender.Outcome.Stop -> {
                    stopFor(o.reason)
                    return
                }
            }
            delay(wait)
        }
    }

    private fun onEvent(event: DriverEvent) {
        when (event) {
            is DriverEvent.Offered -> showOffer(event.offer)
            is DriverEvent.Taken -> offers.close(event.rideId, "taken")
            is DriverEvent.OfferClosed -> offers.close(event.rideId, event.reason)
            is DriverEvent.StatusChanged -> when (event.status) {
                DriverStatus.Approved -> Unit
                DriverStatus.Suspended -> stopFor(StopReason.Suspended)
                else -> stopFor(StopReason.NotApproved)
            }
            is DriverEvent.WentOffline -> scope?.launch { if (onlineMode.current()) availability.goOnline(lastFix) }
        }
    }

    private fun stopFor(reason: StopReason) {
        tracking.update { it.copy(running = false, stopReason = reason) }
        CoroutineScope(Dispatchers.IO).launch { onlineMode.set(false) }
        LocationFlush.enqueue(this)
        shutdown()
    }

    private fun goOffline() {
        CoroutineScope(Dispatchers.IO).launch {
            onlineMode.set(false)
            availability.goOffline()
            LocationFlush.enqueue(this@DriverLocationService)
        }
        tracking.update { it.copy(running = false) }
        shutdown()
    }

    private fun shutdown() {
        scope?.cancel()
        scope = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        scope?.cancel()
        scope = null
        tracking.update { it.copy(running = false) }
        super.onDestroy()
    }

    companion object {
        const val ACTION_GO_OFFLINE = "ph.mabinay.mabigo.driver.GO_OFFLINE"
        const val NOTIFICATION_ID = 1001
        private const val HEARTBEAT_MS = 60_000L

        /** Foreground with type location (Android 10+ needs the type; 14+ checks the permission). */
        fun startForegroundCompat(service: Service) {
            val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
            ServiceCompat.startForeground(service, NOTIFICATION_ID, TrackingNotifications.online(service), type)
        }

        /** Call only from the visible "Go Online" tap. */
        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, DriverLocationService::class.java))
        }

        fun goOffline(context: Context) {
            context.startService(Intent(context, DriverLocationService::class.java).setAction(ACTION_GO_OFFLINE))
        }
    }
}
