package ph.mabinay.mabigo.core.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ph.mabinay.mabigo.core.model.GeoPoint
import kotlin.math.abs
import kotlin.math.pow

class MapFitTest {
    private val hall = GeoPoint(9.734, 122.926)

    @Test
    fun `all points fit in the free area`() {
        val far = GeoPoint(9.80, 122.99)
        val (center, zoom) = MapFit.fit(listOf(hall, far), 400f, 300f)
        val world = 256 * 2.0.pow(zoom.toDouble())
        listOf(hall, far).forEach {
            assertTrue(abs(MapFit.x(it.longitude) - MapFit.x(center.longitude)) * world <= 200)
            assertTrue(abs(MapFit.y(it.latitude) - MapFit.y(center.latitude)) * world <= 150)
        }
    }

    @Test
    fun `one point is centred without zooming in too far`() {
        val (center, zoom) = MapFit.fit(listOf(hall), 400f, 300f)
        assertEquals(hall.latitude, center.latitude, 1e-9)
        assertEquals(hall.longitude, center.longitude, 1e-9)
        assertEquals(16.5f, zoom, 0.001f)
    }

    @Test
    fun `zoom converts to MapLibre and back`() {
        assertEquals(16.0, toNativeZoom(17f), 0.0)
        assertEquals(17f, fromNativeZoom(16.0), 0f)
    }
}
