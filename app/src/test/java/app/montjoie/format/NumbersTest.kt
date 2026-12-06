package app.montjoie.format

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class NumbersTest {
    private val us = NumberStyle("en", '.', ",")
    private val fr = NumberStyle("fr", ',', " ")

    @Test
    fun roundsHalvesUp() {
        assertEquals("1.3", us.fixed(1.25, 1))
        assertEquals("0.2", us.fixed(0.15, 1)) // 0.15 is a hair below in binary, but reads as 0.15
        assertEquals("1.01", us.fixed(1.005, 2))
        assertEquals("100.0", us.fixed(99.95, 1))
        assertEquals("10", us.fixed(9.5, 0))
        assertEquals("-1.5", us.fixed(-1.46, 1))
        assertEquals("0.00001", us.fixed(1e-5, 5))
        assertEquals("0", us.fixed(1e-9, 0))
        assertEquals("12345678901.2", us.fixed(1.23456789012e10, 1))
    }

    @Test
    fun padsAndGroups() {
        assertEquals("05,500", fr.fixed(5.5, 3, intDigits = 2))
        assertEquals("1,250", us.grouped(1250))
        assertEquals("4 809", fr.grouped(4809))
        assertEquals("-1,234,567", us.grouped(-1234567))
        assertEquals("999", us.grouped(999))
    }

    @Test
    fun takesSymbolsFromTheLocale() {
        assertEquals(fr, NumberStyle.of(Locale.FRANCE))
        assertEquals(us, NumberStyle.of(Locale.US))
    }
}
