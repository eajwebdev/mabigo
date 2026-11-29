package ph.mabinay.mabigo.core.realtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ExponentialBackoffTest {

    @Test
    fun `doubles until the cap without jitter`() {
        val b = ExponentialBackoff(baseMs = 1_000, maxMs = 30_000, jitterRatio = 0.0)
        val delays = List(7) { b.nextDelayMs() }
        assertEquals(listOf(1_000L, 2_000L, 4_000L, 8_000L, 16_000L, 30_000L, 30_000L), delays)
    }

    @Test
    fun `reset starts over`() {
        val b = ExponentialBackoff(jitterRatio = 0.0)
        repeat(4) { b.nextDelayMs() }
        b.reset()
        assertEquals(0, b.attempt)
        assertEquals(1_000L, b.nextDelayMs())
    }

    @Test
    fun `jitter stays within 20 percent and never above the cap`() {
        val b = ExponentialBackoff(baseMs = 1_000, maxMs = 30_000, jitterRatio = 0.2, random = Random(42))
        repeat(20) { i ->
            val expected = minOf(1_000.0 * (1 shl minOf(i, 10)), 30_000.0)
            val d = b.nextDelayMs()
            assertTrue("attempt $i delay $d", d >= (expected * 0.8).toLong() && d <= 30_000L)
            assertTrue("attempt $i delay $d", d <= (expected * 1.2).toLong())
        }
    }

    @Test
    fun `channel helpers`() {
        assertEquals("private-ride.7", RealtimeChannels.ride(7))
        assertEquals("private-driver.3", RealtimeChannels.driver(3))
        assertTrue(RealtimeChannels.isPrivate(RealtimeChannels.ADMIN))
        assertTrue(!RealtimeChannels.isPrivate(RealtimeChannels.SMOKE_TEST))
    }
}
