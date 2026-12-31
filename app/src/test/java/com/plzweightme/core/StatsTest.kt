package com.plzweightme.core

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StatsTest {
    private val today = LocalDate.of(2027, 1, 30)
    private val goal = Goal(90_000, 80_000)

    /** One weight for each day, the last one today. */
    private fun days(vararg grams: Int) = grams.mapIndexed { i, weight ->
        Day(today.minusDays(grams.size - 1L - i), weight)
    }

    private fun milestone(goal: Goal?, vararg grams: Int): String? {
        val days = days(*grams)
        val entries = days.map { Entry(0, it.date.atTime(7, 0), it.grams) }
        return Milestone.of(days, Summary.of(entries, today)!!, goal)
    }

    @Test
    fun `finds the pace and the day of the goal`() {
        // 100 grams less each day, down to 85 kg today. 5 kg to go takes 50 days.
        val steady = Pace.of(days(*IntArray(28) { 87_700 - it * 100 }), today)!!
        assertEquals(-700.0, steady.perWeek, 0.001)
        assertEquals(today.plusDays(50), steady.goalDay(goal))
        assertNull(steady.goalDay(Goal(80_000, 90_000)))
        // Older weights don't count, and one odd day hardly does.
        val odd = IntArray(60) { if (it < 32) 60_000 else 90_900 - it * 100 }.also { it[45] += 1_000 }
        assertEquals(-700.0, Pace.of(days(*odd), today)!!.perWeek, 30.0)
    }

    @Test
    fun `doesn't guess a day without a reason`() {
        assertNull(Pace.of(days(*IntArray(13) { 85_000 }), today))
        assertNull(Pace.of(listOf(Day(today.minusDays(20), 86_000), Day(today, 85_000)), today))
        assertNull(Pace.of(days(*IntArray(28) { 85_000 }), today.plusDays(28)))
        assertNull(Pace.of(emptyList(), today))
        assertNull(Pace.of(days(*IntArray(28) { 85_000 }), today)!!.goalDay(goal))
        assertNull(Pace.of(days(*IntArray(28) { 85_000 + it * 50 }), today)!!.goalDay(goal))
        // 10 grams a day would take 14 years.
        assertNull(Pace.of(days(*IntArray(28) { 130_000 - it * 10 }), today)!!.goalDay(goal))
        // The line is already there, but today's weight isn't.
        val almost = days(*IntArray(28) { 82_000 - it * 100 })
        assertEquals(today.plusDays(1), Pace.of(almost, today)!!.goalDay(goal))
    }

    @Test
    fun `counts days in a row`() {
        fun streak(vararg back: Long) =
            Streak(back.sortedDescending().map { Day(today.minusDays(it), 85_000) }, today)
        assertEquals(3, streak(0, 1, 2, 4, 5, 6, 7).current)
        assertEquals(4, streak(0, 1, 2, 4, 5, 6, 7).longest)
        assertEquals(2, streak(1, 2, 9).current)
        assertEquals(0, streak(2, 3, 4).current)
        assertEquals(3, streak(2, 3, 4).longest)
        assertEquals(0, streak().longest)
        assertEquals(2, streak(0, 29, 30, 31).thisMonth)
    }

    @Test
    fun `averages each month`() {
        val months = listOf(
            Day(LocalDate.of(2026, 9, 1), 88_000),
            Day(LocalDate.of(2026, 11, 1), 87_000),
            Day(LocalDate.of(2026, 12, 1), 86_000),
            Day(LocalDate.of(2026, 12, 31), 85_000),
        ).perMonth()
        assertEquals(listOf(YearMonth.of(2026, 12), YearMonth.of(2026, 11), YearMonth.of(2026, 9)), months.map { it.month })
        assertEquals(listOf(85_500.0, 87_000.0, 88_000.0), months.map { it.average })
        assertEquals(listOf(-1_500.0, null, null), months.map { it.change })
    }

    @Test
    fun `celebrates whole kilograms, records and the goal`() {
        val before = IntArray(7) { 86_500 }
        assertEquals("4 kg lost!", milestone(goal, *before, 86_100, 86_000))
        assertEquals("New lowest weight!", milestone(goal, *before, 86_200, 86_100))
        // Only while it lasts.
        assertNull(milestone(goal, *before, 86_100, 86_200))
        assertNull(milestone(goal, *before, 86_600))
        assertNull(milestone(null, *before, 86_100))
        assertEquals(Milestone.GOAL, milestone(goal, *before, 79_900))
        // Reached before this week already.
        assertNull(milestone(goal, 80_000, *before, 79_900))
        // In the first week, there is only the start to compare with.
        assertNull(milestone(goal, 90_000, 89_500))
        assertEquals("1 kg lost!", milestone(goal, 90_000, 89_000))
        assertNull(milestone(goal, 91_000))
        // Starting over, with the start weight still in the settings.
        assertNull(milestone(goal, 85_500))
        assertEquals("5 kg lost!", milestone(goal, 85_500, 84_900))
        assertNull(milestone(goal, 79_000))

        val gaining = Goal(50_000, 60_000)
        assertEquals("3 kg gained!", milestone(gaining, *IntArray(7) { 52_900 }, 53_000))
        assertEquals("New highest weight!", milestone(gaining, *IntArray(7) { 53_000 }, 53_100))
    }
}
