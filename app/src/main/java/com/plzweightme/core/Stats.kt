package com.plzweightme.core

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.ceil

/** How fast the weight moves: a straight line through the last 4 weeks, so one odd day hardly counts. */
class Pace private constructor(
    /** In grams. */
    val perWeek: Double,
    private val now: Double,
    private val today: LocalDate,
) {
    /** When the goal is reached if this goes on, or null if it doesn't lead there within 5 years. */
    fun goalDay(goal: Goal): LocalDate? {
        // Less than this is just noise.
        if (abs(perWeek) < 50 || goal.isAway(perWeek)) return null
        val days = ceil((goal.target - now) / perWeek * 7).coerceAtLeast(1.0)
        return if (days > 5 * 365) null else today.plusDays(days.toLong())
    }

    companion object {
        /** Null without at least 4 days in those weeks, with 2 weeks between the first and the last. */
        fun of(days: List<Day>, today: LocalDate): Pace? {
            val recent = days.filter { it.date > today.minusDays(28) && it.date <= today }
            if (recent.size < 4 || ChronoUnit.DAYS.between(recent.first().date, recent.last().date) < 13) return null
            // Days before today, so the line is at 0 today.
            val x = recent.map { -ChronoUnit.DAYS.between(it.date, today).toDouble() }
            val y = recent.map { it.grams.toDouble() }
            val middleX = x.average()
            val middleY = y.average()
            val slope = x.indices.sumOf { (x[it] - middleX) * (y[it] - middleY) } /
                x.sumOf { (it - middleX) * (it - middleX) }
            return Pace(slope * 7, middleY - slope * middleX, today)
        }
    }
}

/** Days in a row with a weight. */
class Streak(days: List<Day>, today: LocalDate) {
    /** Still counts when today's weight isn't logged yet. */
    val current: Int
    val longest: Int

    /** Days with a weight since the first of this month. */
    val thisMonth = days.count { it.date <= today && YearMonth.from(it.date) == YearMonth.from(today) }

    init {
        var run = 0
        var best = 0
        var before: LocalDate? = null
        for (day in days.filter { it.date <= today }) {
            run = if (day.date == before?.plusDays(1)) run + 1 else 1
            best = maxOf(best, run)
            before = day.date
        }
        longest = best
        current = if (before != null && before >= today.minusDays(1)) run else 0
    }
}

/** The average of a month in grams, and how it differs from the month before if that has weights. */
class Month(val month: YearMonth, val average: Double, val change: Double?)

/** Newest first. */
fun List<Day>.perMonth(): List<Month> {
    val averages = groupBy { YearMonth.from(it.date) }.mapValues { (_, days) -> days.map { it.grams }.average() }
    return averages.toSortedMap(reverseOrder()).map { (month, average) ->
        Month(month, average, averages[month.minusMonths(1)]?.let { average - it })
    }
}

/** What there is to celebrate about the last 7 days, compared with everything before them. */
object Milestone {
    const val GOAL = "Goal reached!"

    /** Null if there is nothing, or no goal, because then it isn't clear what is good. */
    fun of(days: List<Day>, week: Summary, goal: Goal?): String? {
        if (goal == null) return null
        val latest = week.latest.grams
        val older = days.filter { it.date < week.from }.map { it.grams }
        // The first weight ever is where things begin, and not something that happened this week.
        val before = older.ifEmpty { listOf(days.first().grams) }
        if (goal.reached(latest)) return if (before.any { goal.reached(it) }) null else GOAL

        val losing = goal.target <= goal.start
        val kilos = goal.kilos(latest)
        if (kilos > before.maxOf { goal.kilos(it) }) {
            return if (losing) "$kilos kg lost!" else "$kilos kg gained!"
        }
        val all = before + week.days.map { it.grams }
        return when {
            older.isEmpty() -> null
            losing && latest < before.min() && latest == all.min() -> "New lowest weight!"
            !losing && latest > before.max() && latest == all.max() -> "New highest weight!"
            else -> null
        }
    }
}
