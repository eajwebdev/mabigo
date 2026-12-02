package ph.mabinay.mabigo.core.designsystem.component

import org.junit.Assert.assertEquals
import org.junit.Test

class CursorAfterFormatTest {
    @Test
    fun `typing at the end keeps the cursor at the end when a space is added`() {
        assertEquals(6, cursorAfterFormat("09181", 5, "0918 1"))
    }

    @Test
    fun `editing in the middle keeps the same digits before the cursor`() {
        // "0918 123 4567", cursor after 0918 1, a 9 is inserted -> 0918 1|9
        assertEquals(7, cursorAfterFormat("0918 1923 4567", 7, "0918 192 3456"))
    }

    @Test
    fun `a removed separator does not move the cursor past the text`() {
        assertEquals(4, cursorAfterFormat("0918 ", 5, "0918"))
    }
}
