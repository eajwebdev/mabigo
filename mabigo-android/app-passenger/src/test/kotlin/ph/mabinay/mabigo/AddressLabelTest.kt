package ph.mabinay.mabigo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ph.mabinay.mabigo.data.AddressLabel

class AddressLabelTest {
    @Test
    fun `drops plus code, postcode, province and country`() {
        assertEquals(
            "Kabankalan - Mabinay - Bais Rd, Mabinay",
            AddressLabel.clean("PWHG+RH8, Kabankalan - Mabinay - Bais Rd, Mabinay, 6207 Negros Oriental, Philippines"),
        )
    }

    @Test
    fun `keeps a short street and town as is`() {
        assertEquals("Rizal St, Mabinay", AddressLabel.clean("Rizal St, Mabinay"))
    }

    @Test
    fun `a line with only plus code and country is not a label`() {
        assertNull(AddressLabel.clean("PWHG+RH8, Philippines"))
        assertNull(AddressLabel.clean("  "))
    }
}
