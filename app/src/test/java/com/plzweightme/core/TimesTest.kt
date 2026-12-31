package com.plzweightme.core

import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Test

class TimesTest {
    private val eight = LocalTime.of(20, 0)
    private fun at(text: String) = LocalDateTime.parse(text)

    @Test
    fun `reminds today, or tomorrow if the time has passed`() {
        assertEquals(at("2026-12-31T20:00"), Times.nextDaily(at("2026-12-31T19:59:59"), eight))
        assertEquals(at("2027-01-01T20:00"), Times.nextDaily(at("2026-12-31T20:00"), eight))
    }

    @Test
    fun `posts on the next chosen day`() {
        // 3 January 2027 is a Sunday.
        assertEquals(at("2027-01-03T20:00"), Times.nextWeekly(at("2026-12-31T10:00"), DayOfWeek.SUNDAY, eight))
        assertEquals(at("2027-01-03T20:00"), Times.nextWeekly(at("2027-01-03T19:00"), DayOfWeek.SUNDAY, eight))
        assertEquals(at("2027-01-10T20:00"), Times.nextWeekly(at("2027-01-03T20:00"), DayOfWeek.SUNDAY, eight))
    }

    @Test
    fun `keeps only the newest missed week`() {
        val due = at("2027-01-03T20:00")
        assertEquals(due, Times.newestDue(due, at("2027-01-05T08:00")))
        assertEquals(at("2027-01-17T20:00"), Times.newestDue(due, at("2027-01-18T08:00")))
    }
}
