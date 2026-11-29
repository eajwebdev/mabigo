package ph.mabinay.mabigo

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import okhttp3.OkHttpClient
import ph.mabinay.mabigo.core.ui.MabiImageLoader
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
class MabiGoApplication : Application(), SingletonImageLoader.Factory {
    @Inject lateinit var sessionKeeper: SessionKeeper
    @Inject lateinit var okHttpClient: OkHttpClient

    override fun newImageLoader(context: PlatformContext): ImageLoader = MabiImageLoader.create(this, okHttpClient)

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
