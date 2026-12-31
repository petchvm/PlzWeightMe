package com.plzweightme.core

import java.time.LocalDate

/** The 7 days ending on [to], compared with the 7 days before. */
class Summary private constructor(
    val from: LocalDate,
    val to: LocalDate,
    val days: List<Day>,
    /** In grams. */
    val average: Double,
    /** In grams, or null if nothing was logged the week before. */
    val change: Double?,
) {
    val latest: Day get() = days.last()

    companion object {
        /** Null if nothing was logged in those 7 days. */
        fun of(entries: List<Entry>, to: LocalDate): Summary? {
            val from = to.minusDays(6)
            val days = entries.perDay()
            val week = days.filter { it.date in from..to }
            if (week.isEmpty()) return null
            val before = days.filter { it.date in from.minusDays(7)..to.minusDays(7) }
            val average = week.map { it.grams }.average()
            val change = if (before.isEmpty()) null else average - before.map { it.grams }.average()
            return Summary(from, to, week, average, change)
        }
    }
}
