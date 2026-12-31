package com.plzweightme.core

import java.time.LocalDateTime
import java.time.chrono.IsoChronology
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.DateTimeParseException
import java.time.format.FormatStyle
import java.util.Locale

/** Reads what WeightLogger writes with Export > CSV. */
object WeightLoggerCsv {

    /** [unread] counts lines that should have held a weight but didn't make sense. */
    class Result(val entries: List<Entry>, val unread: Int)

    // The dates aren't in quotes, and "December 31, 2026" has a comma of its own. So this counts
    // the 9 columns after the date, instead of splitting at every comma.
    private val LINE = Regex("""(.+),(\d+(?:\.\d+)?)(?:,[^,]*){8}""")

    /** WeightLogger writes dates in the language of the phone, so that is tried first. */
    fun read(text: String, phone: Locale): Result {
        val formats = formats(phone)
        val lines = text.removePrefix("\uFEFF").lines().drop(1).filter { it.isNotBlank() }
        val entries = lines.mapNotNull { line ->
            val (date, weight) = LINE.matchEntire(line.trim())?.destructured ?: return@mapNotNull null
            val at = formats.firstNotNullOfOrNull { parse(date, it) } ?: return@mapNotNull null
            Kg.parse(weight)?.let { Entry(0, at, it) }
        }
        return Result(entries, lines.size - entries.size)
    }

    private fun parse(date: String, format: DateTimeFormatter): LocalDateTime? = try {
        LocalDateTime.parse(plainSpaces(date), format)
    } catch (e: DateTimeParseException) {
        null
    }

    private fun formats(phone: Locale): List<DateTimeFormatter> {
        val own = pattern(phone, FormatStyle.LONG, null) + " " + pattern(phone, null, FormatStyle.SHORT)
        val english = listOf("MMMM d, yyyy", "d MMMM yyyy")
            .flatMap { listOf("$it H:mm", "$it h:mm a") }
        return listOf(formatter(own, phone)) + english.map { formatter(it, Locale.US) }
    }

    private fun pattern(locale: Locale, date: FormatStyle?, time: FormatStyle?) =
        DateTimeFormatterBuilder.getLocalizedDateTimePattern(date, time, IsoChronology.INSTANCE, locale)

    private fun formatter(pattern: String, locale: Locale) = DateTimeFormatterBuilder()
        .parseCaseInsensitive()
        .appendPattern(plainSpaces(pattern))
        .toFormatter(locale)

    /** Newer phones put special narrow spaces in front of AM and PM. */
    private fun plainSpaces(text: String) = text.replace('\u202F', ' ').replace('\u00A0', ' ').trim()
}
