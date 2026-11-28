package ph.mabinay.mabigo.driver.tracking

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import androidx.hilt.work.HiltWorker
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import ph.mabinay.mabigo.core.model.format.Peso
import ph.mabinay.mabigo.driver.MainActivity
import ph.mabinay.mabigo.driver.R
import ph.mabinay.mabigo.driver.data.OfferDto
import java.util.concurrent.TimeUnit
import ph.mabinay.mabigo.core.designsystem.R as DsR

object TrackingNotifications {
    const val CHANNEL_TRACKING = "tracking"
    const val CHANNEL_OFFERS = "offers"
    const val CHANNEL_ACCOUNT = "account"
    const val EXTRA_OPEN_OFFER = "open_offer"

    /** Channels exist only on Android 8+. */
    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_TRACKING, context.getString(R.string.notif_channel_tracking), NotificationManager.IMPORTANCE_LOW).apply {
                description = context.getString(R.string.notif_channel_tracking_desc)
                setShowBadge(false)
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_OFFERS, context.getString(R.string.notif_channel_offers), NotificationManager.IMPORTANCE_HIGH).apply {
                description = context.getString(R.string.notif_channel_offers_desc)
                enableVibration(true)
                vibrationPattern = OfferAlerts.PATTERN
                setSound(
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT).build(),
                )
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ACCOUNT, context.getString(R.string.notif_channel_account), NotificationManager.IMPORTANCE_DEFAULT),
        )
    }

    private fun openApp(context: Context, extra: Boolean = false): PendingIntent = PendingIntent.getActivity(
        context,
        if (extra) 2 else 1,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .apply { if (extra) putExtra(EXTRA_OPEN_OFFER, true) },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** "MabiGo: You're online, location shared with the LGU" + Go Offline action. */
    fun online(context: Context): Notification {
        val goOffline = PendingIntent.getService(
            context,
            3,
            Intent(context, DriverLocationService::class.java).setAction(DriverLocationService.ACTION_GO_OFFLINE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(context, CHANNEL_TRACKING)
            .setSmallIcon(DsR.drawable.mabigo_mark_white)
            .setColor(ContextCompat.getColor(context, DsR.color.mabigo_pink))
            .setContentTitle(context.getString(R.string.notif_online_title))
            .setContentText(context.getString(R.string.notif_online_body))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openApp(context))
            .addAction(0, context.getString(R.string.notif_go_offline), goOffline)
            .build()
    }

    fun canNotify(context: Context) = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun notify(context: Context, id: Int, notification: Notification) {
        if (!canNotify(context)) return
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
        }
    }

    fun account(context: Context, title: String, body: String) = notify(
        context,
        2001,
        NotificationCompat.Builder(context, CHANNEL_ACCOUNT)
            .setSmallIcon(DsR.drawable.mabigo_mark_white)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(openApp(context))
            .build(),
    )

    fun offer(context: Context, offer: OfferDto) {
        val body = context.getString(
            R.string.notif_offer_body,
            offer.distanceToPickupKm ?: 0.0,
            offer.pickup.address ?: offer.pickup.details ?: "",
        )
        notify(
            context,
            OFFER_NOTIFICATION_ID,
            NotificationCompat.Builder(context, CHANNEL_OFFERS)
                .setSmallIcon(DsR.drawable.mabigo_mark_white)
                .setColor(ContextCompat.getColor(context, DsR.color.mabigo_pink))
                .setContentTitle(context.getString(R.string.notif_offer_title, offer.fareEstimate?.let(Peso::format) ?: ""))
                .setContentText(body)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_CALL)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setTimeoutAfter(offer.timeoutSeconds * 1_000L)
                .setAutoCancel(true)
                .setContentIntent(openApp(context, extra = true))
                .build(),
        )
    }

    const val OFFER_NOTIFICATION_ID = 1002
}

/** New offer: heads-up notification + sound + vibration (works on API 23 too). */
object OfferAlerts {
    val PATTERN = longArrayOf(0, 600, 300, 600, 300, 900)

    fun alert(context: Context, offer: OfferDto) {
        TrackingNotifications.offer(context, offer)
        runCatching { RingtoneManager.getRingtone(context, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))?.play() }
        vibrate(context)
    }

    @Suppress("DEPRECATION")
    fun vibrate(context: Context) {
        val vibrator = context.getSystemService<Vibrator>() ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createWaveform(PATTERN, -1))
        } else {
            vibrator.vibrate(PATTERN, -1)
        }
    }
}

/** Flushes queued points once there is a network (also after a reboot: WorkManager persists work). */
@HiltWorker
class FlushLocationsWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val queue: LocationQueue,
    private val api: LocationBatchApi,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = when (LocationSender(queue, api).drain()) {
        is LocationSender.Outcome.Failed -> Result.retry()
        else -> Result.success()
    }
}

object LocationFlush {
    fun enqueue(context: Context) {
        val request = OneTimeWorkRequestBuilder<FlushLocationsWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork("flush-locations", ExistingWorkPolicy.KEEP, request)
    }
}

/** After a reboot: send anything left in the queue (never restarts tracking by itself). */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) LocationFlush.enqueue(context)
    }
}
