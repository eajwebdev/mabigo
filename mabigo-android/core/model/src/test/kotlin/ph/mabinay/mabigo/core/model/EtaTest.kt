package ph.mabinay.mabigo.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EtaTest {
    private val start = GeoPoint(9.7296, 122.9237)

    /** ~[meters] north of [p] (1 deg latitude = 111 195 m). */
    private fun north(p: GeoPoint, meters: Double) = GeoPoint(p.latitude + meters / 111_195.0, p.longitude)

    @Test
    fun `distance matches haversine`() {
        assertEquals(1_000.0, start.distanceMetersTo(north(start, 1_000.0)), 1.0)
    }

    @Test
    fun `formula is straight line x 1_4 over speed`() {
        // 2 km straight = 2.8 km road; at 30 km/h = 5.6 min -> 6
        assertEquals(6, Eta.minutes(start, north(start, 2_000.0), 30.0, VehicleType.HabalHabal))
        // 5 km straight = 7 km road; at 40 km/h = 10.5 min -> 11
        assertEquals(11, Eta.minutes(start, north(start, 5_000.0), 40.0, VehicleType.HabalHabal))
    }

    @Test
    fun `minimum speed 15 km_h habal-habal and 8 km_h pedicab`() {
        val to = north(start, 1_000.0) // 1.4 km road
        // slower than the minimum (or unknown) -> minimum: 1.4 / 15 * 60 = 5.6 -> 6
        assertEquals(6, Eta.minutes(start, to, 3.0, VehicleType.HabalHabal))
        assertEquals(6, Eta.minutes(start, to, null, VehicleType.HabalHabal))
        // pedicab: 1.4 / 8 * 60 = 10.5 -> 11
        assertEquals(11, Eta.minutes(start, to, 2.0, VehicleType.Pedicab))
    }

    @Test
    fun `at least 1 minute and glitch speeds are capped`() {
        assertEquals(1, Eta.minutes(start, north(start, 10.0), 30.0, VehicleType.HabalHabal))
        // 10 km straight = 14 km road; a 500 km/h glitch is capped at 80 km/h -> 10.5 -> 11
        assertEquals(11, Eta.minutes(start, north(start, 10_000.0), 500.0, VehicleType.HabalHabal))
    }

    @Test
    fun `rolling average uses reported speeds of the last 60 s`() {
        var w = SpeedWindow()
        w += SpeedSample(start, 0, speedMps = 100.0) // falls out of the window
        w += SpeedSample(start, 61_000, speedMps = 5.0)
        w += SpeedSample(start, 65_000, speedMps = 7.0)
        assertEquals(2, w.samples.size)
        assertEquals(6.0 * 3.6, w.averageKmh(65_000)!!, 1e-9)
    }

    @Test
    fun `rolling average falls back to distance over time`() {
        var w = SpeedWindow()
        w += SpeedSample(start, 0)
        assertNull("one point: unknown", w.averageKmh(0))
        w += SpeedSample(north(start, 50.0), 4_000)
        assertNull("span under 5 s: unknown", w.averageKmh(4_000))
        w += SpeedSample(north(start, 100.0), 8_000)
        // 100 m in 8 s = 12.5 m/s = 45 km/h
        assertEquals(45.0, w.averageKmh(8_000)!!, 0.2)
        // older samples than the newest are ignored
        assertEquals(w, w + SpeedSample(start, 1_000))
    }

    @Test
    fun `server eta preferred only while fresh`() {
        // fresh: fetched 5 s ago, no newer position
        assertEquals(4, Eta.choose(4, 10_000, false, 7, 15_000))
        // a newer socket position arrived: local
        assertEquals(7, Eta.choose(4, 10_000, true, 7, 15_000))
        // too old: local
        assertEquals(7, Eta.choose(4, 10_000, false, 7, 26_000))
        // no local estimate: stale server value is better than nothing
        assertEquals(4, Eta.choose(4, 10_000, true, null, 60_000))
        assertNull(Eta.choose(null, null, false, null, 0))
    }
}
