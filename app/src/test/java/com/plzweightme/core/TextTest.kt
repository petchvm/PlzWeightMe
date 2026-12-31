package com.plzweightme.core

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TextTest {

    @Test
    fun `keeps two decimals as typed`() {
        assertEquals(85_450, Kg.parse("85.45"))
        assertEquals(85_450, Kg.parse(" 85,45 "))
        assertEquals(85_400, Kg.parse("85.4"))
        assertEquals(85_000, Kg.parse("85"))
        assertEquals(85_000, Kg.parse("85."))
        assertEquals(85_460, Kg.parse("85.455"))
        for (typed in listOf("85.45", "85.4", "85.0", "85.05", "100.01")) {
            assertEquals(typed, Kg.number(Kg.parse(typed)!!))
        }
    }

    @Test
    fun `turns down what can't be a weight`() {
        for (typed in listOf("", "abc", "8", "850", "-85", "1.2.3", ".", "8 5")) {
            assertNull(typed, Kg.parse(typed))
        }
    }

    @Test
    fun `shows averages and changes`() {
        assertEquals("85.33 kg", Kg.text(85_333.3))
        assertEquals("+0.65 kg", Kg.change(645.0))
        assertEquals("-0.65 kg", Kg.change(-645.0))
        assertEquals("-0.4 kg", Kg.change(-400.0))
        assertEquals("0.0 kg", Kg.change(-4.9))
        assertEquals("0.0 kg", Kg.change(0.0))
    }

    @Test
    fun `names the month once if it can`() {
        assertEquals("4 to 10 Jan", span(LocalDate.of(2027, 1, 4), LocalDate.of(2027, 1, 10)))
        assertEquals("28 Dec to 3 Jan", span(LocalDate.of(2026, 12, 28), LocalDate.of(2027, 1, 3)))
    }
}
