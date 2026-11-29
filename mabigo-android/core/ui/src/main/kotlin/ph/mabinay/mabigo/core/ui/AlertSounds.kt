package ph.mabinay.mabigo.core.ui

import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import androidx.annotation.RawRes

/**
 * Bundled app sounds (prompt 10: offer ring, "Driver found" chime).
 *
 * Silent / vibrate mode and Do Not Disturb are respected: sound only plays when the ringer is
 * in normal mode and DND is off. The sounds use the notification/ringtone streams (never the
 * alarm stream), so the phone's own ring volume applies too.
 */
object AlertSounds {

    /** Pure policy (unit tested). [interruptionFilter] 0 = unknown, treated as "all". */
    fun soundAllowed(ringerMode: Int, interruptionFilter: Int): Boolean =
        ringerMode == AudioManager.RINGER_MODE_NORMAL &&
            (interruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALL || interruptionFilter == NotificationManager.INTERRUPTION_FILTER_UNKNOWN)

    fun vibrationAllowed(ringerMode: Int): Boolean = ringerMode != AudioManager.RINGER_MODE_SILENT

    fun canPlaySound(context: Context): Boolean {
        val ringer = (context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager)?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
        val filter = (context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)?.currentInterruptionFilter ?: NotificationManager.INTERRUPTION_FILTER_UNKNOWN
        return soundAllowed(ringer, filter)
    }

    fun canVibrate(context: Context): Boolean =
        vibrationAllowed((context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager)?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL)

    /** One short sound on the notification stream (e.g. "Driver found"). */
    fun playOnce(context: Context, @RawRes sound: Int) {
        if (!canPlaySound(context)) return
        create(context, sound, AudioAttributes.USAGE_NOTIFICATION_EVENT)?.apply {
            setOnCompletionListener { it.release() }
            start()
        }
    }

    internal fun create(context: Context, @RawRes sound: Int, usage: Int): MediaPlayer? = runCatching {
        val afd = context.resources.openRawResourceFd(sound) ?: return null
        MediaPlayer().apply {
            setAudioAttributes(AudioAttributes.Builder().setUsage(usage).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            afd.use { setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            prepare()
        }
    }.getOrNull()
}

/** A sound that loops until [stop] (driver offer ring), on the ringtone stream. */
class LoopingSound(private val context: Context, @RawRes private val sound: Int) {
    private var player: MediaPlayer? = null

    val isPlaying: Boolean get() = player != null

    fun start() {
        if (player != null || !AlertSounds.canPlaySound(context)) return
        player = AlertSounds.create(context, sound, AudioAttributes.USAGE_NOTIFICATION_RINGTONE)?.apply {
            isLooping = true
            start()
        }
    }

    fun stop() {
        player?.let { runCatching { it.stop() }; it.release() }
        player = null
    }
}
