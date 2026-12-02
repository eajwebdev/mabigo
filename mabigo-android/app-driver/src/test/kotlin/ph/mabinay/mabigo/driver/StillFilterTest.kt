package ph.mabinay.mabigo.driver

import org.junit.Assert.assertEquals
import org.junit.Test
import ph.mabinay.mabigo.core.model.LocationFix
import ph.mabinay.mabigo.core.map.MarkerMath
import ph.mabinay.mabigo.core.model.GeoPoint
import ph.mabinay.mabigo.driver.tracking.StillFilter

class StillFilterTest {
    private val start = GeoPoint(9.734, 122.926)
    private fun fix(seconds: Int, meters: Double = 0.0) =
        LocationFix(MarkerMath.offset(start, meters, 90.0), 5f, null, null, seconds * 1_000L)

    @Test
    fun `sends the first fix, movement, and a report every 12 seconds while waiting`() {
        assertEquals(true, StillFilter.shouldSend(null, fix(0), 10f))
        assertEquals(false, StillFilter.shouldSend(fix(0), fix(4, 3.0), 10f))
        assertEquals(true, StillFilter.shouldSend(fix(0), fix(4, 12.0), 10f))
        assertEquals(false, StillFilter.shouldSend(fix(0), fix(8), 10f))
        assertEquals(true, StillFilter.shouldSend(fix(0), fix(12), 10f))
    }
}
