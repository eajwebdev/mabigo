package ph.mabinay.mabigo.core.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ph.mabinay.mabigo.core.model.GeoPoint

class MarkerSmoothingTest {
    private val a = GeoPoint(9.7296, 122.9237)
    private fun north(meters: Double) = GeoPoint(a.latitude + meters / 111_195.0, a.longitude)
    private fun fix(p: GeoPoint, t: Long) = MarkerSmoothing.Fix(p, t)

    @Test
    fun `first fix snaps`() {
        assertEquals(MarkerSmoothing.Move.Snap, MarkerSmoothing.move(null, fix(a, 0)))
    }

    @Test
    fun `jump over 500 m in under 5 s snaps`() {
        assertEquals(MarkerSmoothing.Move.Snap, MarkerSmoothing.move(fix(a, 0), fix(north(600.0), 4_000)))
        assertEquals(MarkerSmoothing.Move.Snap, MarkerSmoothing.move(fix(a, 0), fix(north(501.0), 0)))
    }

    @Test
    fun `500 m or less, or a big move over 5 s or more, animates`() {
        assertTrue(MarkerSmoothing.move(fix(a, 0), fix(north(450.0), 1_000)) is MarkerSmoothing.Move.Animate)
        // after a 2 minute gap the driver really moved 900 m: glide, no snap
        assertTrue(MarkerSmoothing.move(fix(a, 0), fix(north(900.0), 120_000)) is MarkerSmoothing.Move.Animate)
        assertTrue(MarkerSmoothing.move(fix(a, 0), fix(north(600.0), 5_000)) is MarkerSmoothing.Move.Animate)
    }

    @Test
    fun `glide lasts the gap between fixes, clamped`() {
        assertEquals(MarkerSmoothing.Move.Animate(3_000), MarkerSmoothing.move(fix(a, 0), fix(north(10.0), 4_000)))
        assertEquals(MarkerSmoothing.Move.Animate(2_000), MarkerSmoothing.move(fix(a, 0), fix(north(10.0), 2_000)))
        assertEquals(MarkerSmoothing.Move.Animate(400), MarkerSmoothing.move(fix(a, 0), fix(north(1.0), 100)))
    }

    @Test
    fun `accuracy over 100 m is ignored`() {
        assertTrue(MarkerSmoothing.isUsable(null))
        assertTrue(MarkerSmoothing.isUsable(100.0))
        assertFalse(MarkerSmoothing.isUsable(100.1))
    }
}
