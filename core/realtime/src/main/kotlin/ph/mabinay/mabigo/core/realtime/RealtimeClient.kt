package ph.mabinay.mabigo.core.realtime

import android.util.Log
import com.pusher.client.Pusher
import com.pusher.client.PusherOptions
import com.pusher.client.channel.PrivateChannelEventListener
import com.pusher.client.channel.PusherEvent
import com.pusher.client.connection.ConnectionEventListener
import com.pusher.client.connection.ConnectionState
import com.pusher.client.connection.ConnectionStateChange
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import ph.mabinay.mabigo.core.model.MabiGoEnvironment
import ph.mabinay.mabigo.core.network.NetworkMonitor
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Real-time updates from Laravel Reverb.
 *
 * ```
 * realtime.connect()                                   // e.g. when the ride screen starts
 * realtime.channel(RealtimeChannels.ride(id))          // Flow<RealtimeEvent>, auto subscribe/unsubscribe
 *     .filterIsInstance<RealtimeEvent.Message>()
 * realtime.connectionState                             // fall back to polling when !isConnected
 * ```
 */
interface RealtimeClient {
    val connectionState: StateFlow<RealtimeConnectionState>

    /** Every event of every subscribed channel. */
    val events: SharedFlow<RealtimeEvent>

    /** Starts (and keeps) the socket connected, reconnecting with backoff until [disconnect]. */
    fun connect()

    fun disconnect()

    /**
     * Events of one channel while collected. Subscribes on first collector, unsubscribes after
     * the last one stops. Private channels (`private-...`) are authorized with the bearer token.
     */
    fun channel(name: String): Flow<RealtimeEvent>
}

@Singleton
class PusherRealtimeClient @Inject constructor(
    private val env: MabiGoEnvironment,
    private val authorizer: SanctumChannelAuthorizer,
    private val networkMonitor: NetworkMonitor,
) : RealtimeClient {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    // Capped at 15 s so the apps are back on the socket soon after Reverb returns (prompt 09).
    private val backoff = ExponentialBackoff(maxMs = 15_000)
    private val lock = Any()

    private val _state = MutableStateFlow<RealtimeConnectionState>(RealtimeConnectionState.Idle)
    override val connectionState: StateFlow<RealtimeConnectionState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<RealtimeEvent>(
        extraBufferCapacity = 64,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    override val events: SharedFlow<RealtimeEvent> = _events.asSharedFlow()

    @Volatile private var wanted = false
    @Volatile private var lastError: String? = null
    private var reconnectJob: Job? = null
    private var networkJob: Job? = null
    private val refCounts = HashMap<String, Int>()

    private val pusher: Pusher by lazy {
        val reverb = env.reverb
        val options = PusherOptions()
            .setHost(reverb.host)
            .setWsPort(reverb.port)
            .setWssPort(reverb.port)
            .setUseTLS(reverb.useTls)
            .setChannelAuthorizer(authorizer)
            // Detect dead sockets quickly so the UI can switch to polling.
            .setActivityTimeout(30_000)
            .setPongTimeout(15_000)
            // Short internal retries; our own backoff loop takes over after that.
            .setMaxReconnectionAttempts(3)
            .setMaxReconnectGapInSeconds(10)
        Pusher(reverb.appKey, options)
    }

    private val connectionListener = object : ConnectionEventListener {
        override fun onConnectionStateChange(change: ConnectionStateChange) {
            when (change.currentState) {
                ConnectionState.CONNECTED -> {
                    backoff.reset()
                    lastError = null
                    _state.value = RealtimeConnectionState.Connected(pusher.connection.socketId)
                }
                ConnectionState.CONNECTING -> if (_state.value !is RealtimeConnectionState.Reconnecting) {
                    _state.value = RealtimeConnectionState.Connecting
                }
                ConnectionState.RECONNECTING ->
                    _state.value = RealtimeConnectionState.Reconnecting(backoff.attempt + 1, 0, lastError)
                ConnectionState.DISCONNECTED -> if (wanted) scheduleReconnect() else _state.value = RealtimeConnectionState.Idle
                else -> Unit
            }
        }

        override fun onError(message: String?, code: String?, e: Exception?) {
            lastError = message ?: e?.message
            Log.w(TAG, "Reverb error code=$code: $lastError")
        }
    }

    private val channelListener = object : PrivateChannelEventListener {
        override fun onEvent(event: PusherEvent) {
            val name = event.eventName ?: return
            if (name.startsWith("pusher:") || name.startsWith("pusher_internal:")) return
            _events.tryEmit(RealtimeEvent.Message(event.channelName ?: "", name, event.data ?: "{}"))
        }

        override fun onSubscriptionSucceeded(channelName: String) {
            _events.tryEmit(RealtimeEvent.Subscribed(channelName))
        }

        override fun onAuthenticationFailure(message: String?, e: Exception?) {
            Log.w(TAG, "Channel auth failed: ${message ?: e?.message}")
            // The failing channel name is not passed by the library; report it on all private channels.
            synchronized(lock) { refCounts.keys.filter(RealtimeChannels::isPrivate) }.forEach {
                _events.tryEmit(RealtimeEvent.SubscriptionFailed(it, message ?: e?.message))
            }
        }
    }

    override fun connect() {
        if (!env.reverb.isConfigured) {
            _state.value = RealtimeConnectionState.Unavailable("REVERB_APP_KEY is not set in local.properties")
            return
        }
        wanted = true
        reconnectJob?.cancel()
        if (networkJob == null) {
            // Reconnect immediately (no backoff wait) when the phone gets its network back.
            networkJob = scope.launch {
                networkMonitor.isOnline.drop(1).filter { it }.collect {
                    if (wanted && !_state.value.isConnected) {
                        backoff.reset()
                        reconnectJob?.cancel()
                        doConnect()
                    }
                }
            }
        }
        doConnect()
    }

    private fun doConnect() {
        val state = pusher.connection.state
        if (state == ConnectionState.CONNECTED || state == ConnectionState.CONNECTING) return
        if (_state.value !is RealtimeConnectionState.Reconnecting) _state.value = RealtimeConnectionState.Connecting
        pusher.connect(connectionListener, ConnectionState.ALL)
    }

    private fun scheduleReconnect() {
        reconnectJob?.cancel()
        val delayMs = backoff.nextDelayMs()
        _state.value = RealtimeConnectionState.Reconnecting(backoff.attempt, delayMs, lastError)
        reconnectJob = scope.launch {
            delay(delayMs)
            if (wanted) doConnect()
        }
    }

    override fun disconnect() {
        wanted = false
        reconnectJob?.cancel()
        networkJob?.cancel()
        networkJob = null
        if (env.reverb.isConfigured) pusher.disconnect()
        _state.value = RealtimeConnectionState.Idle
    }

    override fun channel(name: String): Flow<RealtimeEvent> = flow {
        acquire(name)
        try {
            events.filter { it.channel == name }.collect { emit(it) }
        } finally {
            release(name)
        }
    }

    private fun acquire(name: String) {
        if (!env.reverb.isConfigured) return
        val first = synchronized(lock) {
            val count = refCounts[name] ?: 0
            refCounts[name] = count + 1
            count == 0
        }
        if (!first) return
        if (RealtimeChannels.isPrivate(name)) {
            pusher.subscribePrivate(name, channelListener).bindGlobal(channelListener)
        } else {
            pusher.subscribe(name, channelListener).bindGlobal(channelListener)
        }
    }

    private fun release(name: String) {
        if (!env.reverb.isConfigured) return
        val last = synchronized(lock) {
            val count = (refCounts[name] ?: 1) - 1
            if (count <= 0) refCounts.remove(name) else refCounts[name] = count
            count <= 0
        }
        if (last) runCatching { pusher.unsubscribe(name) }
    }

    private companion object {
        const val TAG = "MabiGoRealtime"
    }
}
