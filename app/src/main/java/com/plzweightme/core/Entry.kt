package com.plzweightme.core

import java.time.LocalDate
import java.time.LocalDateTime

/** One logged weight. Whole grams, so averages and differences don't pick up rounding errors. */
data class Entry(val id: Long, val at: LocalDateTime, val grams: Int)

/** The weight that counts for a day: the last one logged on it. */
data class Day(val date: LocalDate, val grams: Int)

/** One weight per day, oldest first. */
fun List<Entry>.perDay(): List<Day> =
    groupBy { it.at.toLocalDate() }
        .map { (date, sameDay) -> Day(date, sameDay.maxBy { it.at }.grams) }
        .sortedBy { it.date }
