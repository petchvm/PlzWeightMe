package com.plzweightme.core

import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SummaryTest {
    private val end = LocalDate.of(2027, 1, 2)
    private val goal = Goal(90_000, 80_000)

    private fun entry(at: String, grams: Int) = Entry(0, LocalDateTime.parse(at), grams)

    private val week = listOf(
        entry("2027-01-02T07:00", 85_050),
        entry("2026-12-27T07:00", 85_400),
        entry("2026-12-26T07:00", 86_000),
        entry("2026-12-20T07:00", 86_400),
        entry("2026-12-19T07:00", 99_000),
    )

    @Test
    fun `covers 7 days and compares with the 7 before`() {
        val s = Summary.of(week, end)!!
        assertEquals(LocalDate.of(2026, 12, 27), s.from)
        assertEquals(2, s.days.size)
        assertEquals(85_225.0, s.average, 0.001)
        assertEquals(-975.0, s.change!!, 0.001)
    }

    @Test
    fun `uses the last weight of a day`() {
        val s = Summary.of(
            listOf(entry("2027-01-02T07:00", 88_000), entry("2027-01-02T21:00", 85_000)), end,
        )!!
        assertEquals(listOf(Day(end, 85_000)), s.days)
    }

    @Test
    fun `is empty without weights that week`() {
        assertNull(Summary.of(emptyList(), end))
        assertNull(Summary.of(listOf(entry("2026-12-26T07:00", 85_000)), end))
        assertNull(Summary.of(listOf(entry("2027-01-03T07:00", 85_000)), end))
    }

    @Test
    fun `picks a face that fits`() {
        assertEquals(Mood.NEW, Mood.of(emptyList(), goal, end))
        assertEquals(Mood.WAITING, Mood.of(week, goal, end.plusDays(1)))
        assertEquals(Mood.PROUD, Mood.of(week, goal, end))
        // Not a new lowest weight.
        val lower = week + entry("2026-12-01T07:00", 83_000)
        assertEquals(Mood.HAPPY, Mood.of(lower, goal, end))
        assertEquals(Mood.HAPPY, Mood.of(week, null, end))
        assertEquals(Mood.BRAVE, Mood.of(week, Goal(80_000, 90_000), end))
        assertEquals(Mood.PROUD, Mood.of(week, Goal(90_000, 86_000), end))
    }
}
