package ph.mabinay.mabigo.core.model.format

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class PesoTest {
    @Test
    fun `peso amounts`() {
        assertEquals("₱45", Peso.format(45.0))
        assertEquals("₱45.50", Peso.format(45.5))
        assertEquals("₱1,250", Peso.format(1250.0))
        assertEquals("₱0", Peso.format(0.0))
    }

    @Test
    fun `peso ranges`() {
        assertEquals("₱40–₱55", Peso.range(40.0, 55.0))
        assertEquals("₱40–₱55", Peso.range(55.0, 40.0))
        assertEquals("₱45", Peso.range(45.0, 45.0))
        assertEquals("₱50", Peso.range(null, 50.0))
        assertNull(Peso.range(null, null))
    }
}

class PhPhoneTest {
    @Test
    fun `normalizes like the API`() {
        assertEquals("+639171234567", PhPhone.normalize("0917 123 4567"))
        assertEquals("+639171234567", PhPhone.normalize("+63 917-123-4567"))
        assertEquals("+639171234567", PhPhone.normalize("9171234567"))
        assertEquals("+639171234567", PhPhone.normalize("639171234567"))
        assertNull(PhPhone.normalize("0817 123 4567"))
        assertNull(PhPhone.normalize("0917 123 456"))
        assertFalse(PhPhone.isValid(""))
    }

    @Test
    fun `display and typing format`() {
        assertEquals("0917 123 4567", PhPhone.display("+639171234567"))
        assertEquals("0917 12", PhPhone.formatAsTyped("091712"))
        assertEquals("0917 123 4567", PhPhone.formatAsTyped("09171234567999"))
        assertEquals("0917 123 4567", PhPhone.formatAsTyped("+63 917 123 4567"))
        assertEquals("0917 123 4567", PhPhone.formatAsTyped("639171234567"))
    }
}

