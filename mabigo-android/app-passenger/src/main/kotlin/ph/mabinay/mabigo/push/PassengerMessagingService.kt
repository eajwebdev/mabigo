package ph.mabinay.mabigo.push

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import ph.mabinay.mabigo.MainActivity
import ph.mabinay.mabigo.R
import ph.mabinay.mabigo.core.realtime.ride.RideRefreshSignals
import ph.mabinay.mabigo.data.GuestRepository
import javax.inject.Inject

/**
 * FCM for ride updates while the app is in the background. Only active when
 * app-passenger/google-services.json is present (see README).
 */
@AndroidEntryPoint
class PassengerMessagingService : FirebaseMessagingService() {
    @Inject lateinit var guests: GuestRepository
    @Inject lateinit var refresh: RideRefreshSignals

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // Deprecated in firebase-messaging 25 but still called; the app also re-sends the token after each guest session.
    @Suppress("OVERRIDE_DEPRECATION")
    override fun onNewToken(token: String) {
        scope.launch { guests.registerPushToken(token) }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val event = message.data["event"] ?: return
        val rideId = message.data["ride_id"]?.toLongOrNull()
        rideId?.let(refresh::ping) // an open ride screen refreshes now (socket may be down)
        RideNotifications.show(this, event, rideId)
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}

/** Ride update notifications (channel only on Android 8+, NotificationCompat everywhere). */
object RideNotifications {
    const val CHANNEL_ID = "ride_updates"
    const val EXTRA_RIDE_ID = "ride_id"

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(CHANNEL_ID, context.getString(R.string.notif_channel_rides), NotificationManager.IMPORTANCE_HIGH)
        channel.description = context.getString(R.string.notif_channel_rides_desc)
        context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
    }

    /** Title/body for each FCM `event` sent to guests by mabigo-api (RideStateMachine). */
    fun texts(event: String): Pair<Int, Int>? = when (event) {
        "RideAccepted" -> R.string.notif_accepted_title to R.string.notif_accepted_body
        "DriverArrived" -> R.string.notif_arrived_title to R.string.notif_arrived_body
        "TripStarted" -> R.string.notif_started_title to R.string.notif_started_body
        "RideCompleted" -> R.string.notif_completed_title to R.string.notif_completed_body
        "RideExpired" -> R.string.notif_expired_title to R.string.notif_expired_body
        "RideCancelled" -> R.string.notif_cancelled_title to R.string.notif_cancelled_body
        "RideNoShow" -> R.string.notif_no_show_title to R.string.notif_no_show_body
        else -> null
    }

    fun show(context: Context, event: String, rideId: Long?) {
        val (title, body) = texts(event) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val open = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .apply { rideId?.let { putExtra(EXTRA_RIDE_ID, it) } }
        val pending = PendingIntent.getActivity(
            context,
            (rideId ?: 0L).toInt(),
            open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(ph.mabinay.mabigo.core.designsystem.R.drawable.mabigo_mark_white)
            .setColor(ContextCompat.getColor(context, ph.mabinay.mabigo.core.designsystem.R.color.mabigo_pink))
            .setContentTitle(context.getString(title))
            .setContentText(context.getString(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        try {
            NotificationManagerCompat.from(context).notify((rideId ?: 0L).toInt(), notification)
        } catch (_: SecurityException) {
            // Notification permission revoked between the check and notify.
        }
    }
}
