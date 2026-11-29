package ph.mabinay.mabigo.core.map

import org.junit.Assert.assertEquals
import org.junit.Test
import ph.mabinay.mabigo.core.model.GeoPoint

class MarkerMathTest {
    private val a = GeoPoint(9.7296, 122.9237)
    private val b = GeoPoint(9.7396, 122.9337)

    @Test
    fun `lerp endpoints and midpoint`() {
        assertEquals(a, MarkerMath.lerp(a, b, 0f))
        assertEquals(b.latitude, MarkerMath.lerp(a, b, 1f).latitude, 1e-9)
        val mid = MarkerMath.lerp(a, b, 0.5f)
        assertEquals(9.7346, mid.latitude, 1e-9)
        assertEquals(122.9287, mid.longitude, 1e-9)
    }

    @Test
    fun `lerp clamps fraction`() {
        assertEquals(b.latitude, MarkerMath.lerp(a, b, 2f).latitude, 1e-9)
        assertEquals(a.latitude, MarkerMath.lerp(a, b, -1f).latitude, 1e-9)
    }

    @Test
    fun `lerp crosses the antimeridian the short way`() {
        val mid = MarkerMath.lerp(GeoPoint(0.0, 179.0), GeoPoint(0.0, -179.0), 0.5f)
        assertEquals(180.0, kotlin.math.abs(mid.longitude), 1e-9)
    }

    @Test
    fun `bearing cardinal directions`() {
        val o = GeoPoint(9.73, 122.92)
        assertEquals(0f, MarkerMath.bearingDegrees(o, GeoPoint(9.74, 122.92)), 0.01f)
        assertEquals(90f, MarkerMath.bearingDegrees(o, GeoPoint(9.73, 122.93)), 0.1f)
        assertEquals(180f, MarkerMath.bearingDegrees(o, GeoPoint(9.72, 122.92)), 0.01f)
        assertEquals(270f, MarkerMath.bearingDegrees(o, GeoPoint(9.73, 122.91)), 0.1f)
    }

    @Test
    fun `rotation takes the shortest way`() {
        assertEquals(20f, MarkerMath.shortestRotation(350f, 10f), 1e-4f)
        assertEquals(-20f, MarkerMath.shortestRotation(10f, 350f), 1e-4f)
        assertEquals(180f, MarkerMath.shortestRotation(0f, 180f), 1e-4f)
        assertEquals(0f, MarkerMath.lerpRotation(350f, 10f, 0.5f), 1e-4f)
        assertEquals(355f, MarkerMath.lerpRotation(10f, 340f, 0.5f), 1e-4f)
    }

    @Test
    fun `distance and offset agree`() {
        val p = MarkerMath.offset(a, 250.0, 45.0)
        assertEquals(250.0, MarkerMath.distanceMeters(a, p), 0.5)
        assertEquals(45f, MarkerMath.bearingDegrees(a, p), 0.1f)
        // ~1.1 km per 0.01 deg latitude
        assertEquals(1112.0, MarkerMath.distanceMeters(GeoPoint(9.73, 122.92), GeoPoint(9.74, 122.92)), 2.0)
    }

    @Test
    fun `normalize degrees`() {
        assertEquals(350f, MarkerMath.normalizeDegrees(-10f), 1e-4f)
        assertEquals(10f, MarkerMath.normalizeDegrees(370f), 1e-4f)
    }
}
