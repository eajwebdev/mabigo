package ph.mabinay.mabigo.driver.tracking

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.core.content.getSystemService
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import ph.mabinay.mabigo.core.ui.AlertSounds
import ph.mabinay.mabigo.core.ui.LoopingSound
import ph.mabinay.mabigo.driver.R
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Offer ring (prompt 10): the bundled `res/raw/offer_ring.wav` (synthesized, no copyright) loops
 * with vibration from the moment an offer arrives until the driver accepts, declines, the offer
 * closes ("Already taken", cancelled) or the 20 s countdown ends.
 *
 * Stream choice: USAGE_NOTIFICATION_RINGTONE (ring volume), not the alarm stream: a driver who
 * puts the phone on silent / vibrate or Do Not Disturb gets vibration only (or nothing on
 * silent), like an incoming call. Drivers who want to hear offers keep the ringer on; the
 * battery guide and Home already tell them to keep the app allowed to run.
 */
@Singleton
class OfferRinger @Inject constructor(
    @ApplicationContext private val context: Context,
    private val offers: OfferStore,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val sound by lazy { LoopingSound(context, R.raw.offer_ring) }
    private var started = false

    /** Called once from Application.onCreate. */
    fun start() {
        if (started) return
        started = true
        scope.launch {
            offers.current.collectLatest { state ->
                val until = ringUntilMillis(state) ?: return@collectLatest stop()
                val left = until - System.currentTimeMillis()
                if (left <= 0) return@collectLatest stop()
                ring()
                try {
                    delay(left)
                } finally {
                    stop()
                }
            }
        }
    }

    private fun ring() {
        sound.start()
        if (AlertSounds.canVibrate(context)) vibrator()?.let { v ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) v.vibrate(VibrationEffect.createWaveform(OfferAlerts.PATTERN, 0))
            else @Suppress("DEPRECATION") v.vibrate(OfferAlerts.PATTERN, 0)
        }
    }

    private fun stop() {
        sound.stop()
        vibrator()?.cancel()
    }

    @Suppress("DEPRECATION")
    private fun vibrator(): Vibrator? = context.getSystemService<Vibrator>()

    companion object {
        /** Ring until this time (ms), or null = silent: no offer, closed, accepted/declined. */
        fun ringUntilMillis(state: OfferState?): Long? =
            if (state == null || state.closedReason != null || state.silenced) null
            else state.receivedAtMillis + state.offer.timeoutSeconds * 1_000L
    }
}
