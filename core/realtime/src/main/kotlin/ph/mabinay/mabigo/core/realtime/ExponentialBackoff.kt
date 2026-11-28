package ph.mabinay.mabigo.core.realtime

import kotlin.math.min
import kotlin.random.Random

/**
 * Exponential backoff with jitter: 1 s, 2 s, 4 s, ... capped at [maxMs].
 * Jitter spreads reconnects so many phones don't hit Reverb at the same instant.
 */
class ExponentialBackoff(
    private val baseMs: Long = 1_000,
    private val maxMs: Long = 30_000,
    private val factor: Double = 2.0,
    private val jitterRatio: Double = 0.2,
    private val random: Random = Random.Default,
) {
    var attempt: Int = 0
        private set

    /** Delay before the next attempt, and advances the attempt counter. */
    fun nextDelayMs(): Long {
        val raw = baseMs * Math.pow(factor, attempt.toDouble())
        val capped = min(raw, maxMs.toDouble())
        attempt++
        if (jitterRatio <= 0.0) return capped.toLong()
        val jitter = capped * jitterRatio
        return (capped - jitter + random.nextDouble() * 2 * jitter).toLong().coerceIn(0, maxMs)
    }

    fun reset() {
        attempt = 0
    }
}
