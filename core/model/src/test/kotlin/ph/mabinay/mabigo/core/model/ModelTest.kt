package ph.mabinay.mabigo.core.model

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `enums use the API wire names`() {
        assertEquals("\"habal_habal\"", json.encodeToString(VehicleType.serializer(), VehicleType.HabalHabal))
        assertEquals(RideStatus.OnTrip, json.decodeFromString(RideStatus.serializer(), "\"on_trip\""))
        assertEquals(DriverStatus.Resubmit, json.decodeFromString(DriverStatus.serializer(), "\"resubmit\""))
    }

    @Test
    fun `geo point uses lat lng keys`() {
        val p = json.decodeFromString(GeoPoint.serializer(), """{"lat":9.73,"lng":122.92,"x":1}""")
        assertEquals(GeoPoint(9.73, 122.92), p)
    }

    @Test
    fun `active ride statuses`() {
        assertTrue(RideStatus.Searching.isActive)
        assertFalse(RideStatus.Completed.isActive)
    }

    @Test
    fun `reverb endpoint label`() {
        val cfg = ReverbConfig("10.0.2.2", 8080, useTls = false, appKey = "k")
        assertEquals("ws://10.0.2.2:8080", cfg.endpointLabel)
        assertFalse(cfg.copy(appKey = "").isConfigured)
    }
}
