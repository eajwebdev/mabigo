package ph.mabinay.mabigo.driver.push

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import ph.mabinay.mabigo.core.network.ApiResult
import ph.mabinay.mabigo.core.realtime.ride.RideRefreshSignals
import ph.mabinay.mabigo.driver.R
import ph.mabinay.mabigo.driver.data.DriverAccount
import ph.mabinay.mabigo.driver.data.DriverRides
import ph.mabinay.mabigo.driver.tracking.OfferAlerts
import ph.mabinay.mabigo.driver.tracking.OfferStore
import ph.mabinay.mabigo.driver.tracking.TrackingNotifications
import javax.inject.Inject

/** FCM for drivers (active once app-driver/google-services.json exists). Events from mabigo-api Notify. */
@AndroidEntryPoint
class DriverMessagingService : FirebaseMessagingService() {
    @Inject lateinit var account: DriverAccount
    @Inject lateinit var rides: DriverRides
    @Inject lateinit var offers: OfferStore
    @Inject lateinit var refresh: RideRefreshSignals

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Suppress("OVERRIDE_DEPRECATION")
    override fun onNewToken(token: String) {
        scope.launch { account.registerPushToken(token) }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val event = message.data["event"] ?: return
        // An open trip screen refreshes now even if the socket is down (last rung of the ladder).
        message.data["ride_id"]?.toLongOrNull()?.let(refresh::ping)
        when (event) {
            // Socket may be down: fetch the offer, then alert like the socket path does.
            "RideOffered" -> scope.launch {
                (rides.currentOffer() as? ApiResult.Success)?.data?.let { offer ->
                    offers.show(offer)
                    OfferAlerts.alert(this@DriverMessagingService, offer)
                }
            }
            "DriverStatusChanged" -> {
                scope.launch { account.refresh() }
                TrackingNotifications.account(this, getString(R.string.push_status_title), message.notification?.body ?: getString(R.string.push_status_body))
            }
            "RideCancelled" -> TrackingNotifications.account(this, getString(R.string.push_cancelled_title), getString(R.string.push_cancelled_body))
            "LicenseExpiring" -> TrackingNotifications.account(this, getString(R.string.push_license_title), message.notification?.body ?: getString(R.string.push_license_body))
            "ForcedOffline", "WentOffline" -> TrackingNotifications.account(this, getString(R.string.push_offline_title), message.notification?.body ?: getString(R.string.push_offline_body))
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
