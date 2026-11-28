package ph.mabinay.mabigo

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import ph.mabinay.mabigo.core.network.AuthEvents
import ph.mabinay.mabigo.data.GuestRepository
import ph.mabinay.mabigo.push.RideNotifications
import javax.inject.Inject
import javax.inject.Singleton

@HiltAndroidApp
class MabiGoApplication : Application() {
    @Inject lateinit var sessionKeeper: SessionKeeper

    override fun onCreate() {
        super.onCreate()
        RideNotifications.createChannel(this)
        sessionKeeper.start()
    }
}

/** On any 401 the guest session is silently re-created from the saved name + number. */
@Singleton
class SessionKeeper @Inject constructor(
    private val authEvents: AuthEvents,
    private val guests: GuestRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun start() {
        scope.launch { authEvents.unauthorized.collect { guests.refreshSession() } }
    }
}
