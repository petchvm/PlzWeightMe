package com.plzweightme.core

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.chrono.IsoChronology
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.DateTimeParseException
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * Reads the dates in files from other apps. A date without a time becomes midnight. Dates still to
 * come are not taken, because then something was misread.
 */
class Dates(
    phone: Locale,
    private val zone: ZoneId,
    now: LocalDateTime,
    private val dayZero: LocalDate,
    /** For dates like 3/4/2026. Null to find out from the file. */
    private var monthFirst: Boolean? = null,
) {
    private val latest = now.plusDays(1)
    private val phoneMonthFirst = pattern(phone, FormatStyle.SHORT, null).let { it.indexOf('M') < it.indexOf('d') }
    private val phoneFormats = listOf(FormatStyle.LONG, FormatStyle.MEDIUM).flatMap { date ->
        val day = pattern(phone, date, null)
        listOf("$day ${pattern(phone, null, FormatStyle.SHORT)}", day)
    }.mapNotNull {
        try {
            formatter(it, phone)
        } catch (e: IllegalArgumentException) {
            // A language with something in its dates that this Android can't read back.
            null
        }
    }

    /** Finds out if the day or the month comes first. If the dates fit both, the phone's way is used. */
    fun learn(cells: List<String>) {
        if (monthFirst != null) return
        val pairs = cells.mapNotNull { SHORT.matchEntire(plainSpaces(it)) }
            .map { it.groupValues[1].toInt() to it.groupValues[2].toInt() }
        monthFirst = when {
            pairs.any { it.first > 12 } -> false
            pairs.any { it.second > 12 } -> true
            // 03.04.2026 is only written in places where the day comes first.
            cells.any { DOTS.containsMatchIn(it) } -> false
            else -> phoneMonthFirst
        }
    }

    /** [time] is for files that keep it in another column, and [offset] for times in UTC. */
    fun read(date: String, time: String = "", offset: String = ""): LocalDateTime? {
        var at = try {
            day(plainSpaces(date))
        } catch (e: DateTimeException) {
            // Like 31 February.
            null
        } ?: return null
        if (time.isNotEmpty()) at = at.toLocalDate().atTime(time(plainSpaces(time)) ?: return null)
        OFFSET.find(offset)?.let { at = at.plusSeconds(zoneOf(it.value).totalSeconds.toLong()) }
        return at.truncatedTo(ChronoUnit.MINUTES).takeIf { it <= latest && it.year >= 1900 }
    }

    private fun day(text: String): LocalDateTime? {
        YEAR_FIRST.matchEntire(text)?.let {
            val (year, month, day, rest) = it.destructured
            return LocalDate.of(year.toInt(), month.toInt(), day.toInt()).at(rest)
        }
        SHORT.matchEntire(text)?.let {
            val (first, second, short, rest) = it.destructured
            val year = if (short.length == 2) 2000 + short.toInt() else short.toInt()
            val asMonth = monthFirst ?: (first.toInt() <= 12)
            val (month, day) = if (asMonth) first to second else second to first
            return LocalDate.of(year, month.toInt(), day.toInt()).at(rest)
        }
        if (SECONDS.matches(text)) {
            val time = text.toLong()
            val instant = if (text.length > 11) Instant.ofEpochMilli(time) else Instant.ofEpochSecond(time)
            return LocalDateTime.ofInstant(instant, zone)
        }
        if (DAYS.matches(text)) {
            val minutes = BigDecimal(text) * BigDecimal(MINUTES)
            return dayZero.atStartOfDay().plusMinutes(minutes.setScale(0, RoundingMode.HALF_UP).toLong())
        }
        return written(text)
    }

    /** Dates with the month as a word, in the language of the phone or in English. */
    private fun written(text: String): LocalDateTime? {
        for (format in phoneFormats) parse(text, format)?.let { return it }
        val clock = END_CLOCK.find(text)
        val day = text.take(clock?.range?.first ?: text.length).replace(",", " ").replace(SPACES, " ").trim()
        return ENGLISH.firstNotNullOfOrNull { parse(day, it) }?.toLocalDate()?.at(clock?.value.orEmpty())
    }

    private fun parse(text: String, format: DateTimeFormatter): LocalDateTime? = try {
        val found = format.parseBest(text, LocalDateTime::from, LocalDate::from)
        found as? LocalDateTime ?: (found as LocalDate).atStartOfDay()
    } catch (e: DateTimeParseException) {
        null
    }

    /** Adds the time in [rest]. Null if there is something else in it. */
    private fun LocalDate.at(rest: String): LocalDateTime? {
        if (rest.isBlank()) return atStartOfDay()
        val clock = CLOCK.matchEntire(rest) ?: return null
        val at = atTime(time(clock) ?: return null)
        val offset = clock.groupValues[4]
        if (offset.isEmpty()) return at
        // UTC says nothing about the clock on the wall, so that is moved to the time of the phone.
        val there = zoneOf(offset)
        return if (there == ZoneOffset.UTC) at.atOffset(there).atZoneSameInstant(zone).toLocalDateTime() else at
    }

    private fun time(text: String): LocalTime? {
        CLOCK.matchEntire(text)?.let { return time(it) }
        if (!PART_OF_DAY.matches(text)) return null
        val minutes = (BigDecimal(text) * BigDecimal(MINUTES)).setScale(0, RoundingMode.HALF_UP).toLong()
        return LocalTime.MIDNIGHT.plusMinutes(minutes)
    }

    private fun time(clock: MatchResult): LocalTime? {
        val hour = clock.groupValues[1].toInt()
        val minute = clock.groupValues[2].toInt()
        val half = clock.groupValues[3].lowercase(Locale.ROOT)
        if (hour > 23 || minute > 59 || half.isNotEmpty() && hour !in 1..12) return null
        return LocalTime.of(if (half.isEmpty()) hour else hour % 12 + if (half == "p") 12 else 0, minute)
    }

    private fun zoneOf(text: String): ZoneOffset =
        if (text.equals("Z", ignoreCase = true)) ZoneOffset.UTC else ZoneOffset.of(text.replace(":", ""))

    private companion object {
        const val MINUTES = 24 * 60

        // The hour, the minute, a or p, and the time zone.
        const val TIME = """(\d{1,2}):(\d{2})(?::\d{2}(?:[.,]\d+)?)?\s*(?:([AaPp])\.?\s?[Mm]\.?)?\s*([Zz]|[+-]\d{2}:?\d{2})?"""
        val CLOCK = Regex("""[T,\s]*$TIME""")
        val END_CLOCK = Regex("""[T,\s]+$TIME$""")
        val YEAR_FIRST = Regex("""(\d{4})[-/.](\d{1,2})[-/.](\d{1,2})(\D.*)?""")
        val SHORT = Regex("""(\d{1,2})[-/.](\d{1,2})[-/.](\d{4}|\d{2})(\D.*)?""")
        val DOTS = Regex("""^\d{1,2}\.\d{1,2}\.\d""")
        val OFFSET = Regex("""[+-]\d{2}:?\d{2}""")
        val SPACES = Regex("""\s+""")

        // Seconds or milliseconds since 1970, days since day zero, and a time as a part of a day.
        val SECONDS = Regex("""\d{9,10}|\d{12,13}""")
        val DAYS = Regex("""\d{5}(\.\d+)?""")
        val PART_OF_DAY = Regex("""0(\.\d+)?""")

        val ENGLISH = listOf("MMMM d yyyy", "d MMMM yyyy", "MMM d yyyy", "d MMM yyyy")
            .flatMap { listOf(it, "EEE $it", "EEEE $it") }
            .map { formatter(it, Locale.US) }

        fun pattern(locale: Locale, date: FormatStyle?, time: FormatStyle?): String =
            DateTimeFormatterBuilder.getLocalizedDateTimePattern(date, time, IsoChronology.INSTANCE, locale)

        fun formatter(pattern: String, locale: Locale): DateTimeFormatter = DateTimeFormatterBuilder()
            .parseCaseInsensitive()
            .appendPattern(plainSpaces(pattern))
            .toFormatter(locale)

        /** Newer phones put special narrow spaces in front of AM and PM. */
        fun plainSpaces(text: String) = text.replace('\u202F', ' ').replace('\u00A0', ' ').trim()
    }
}
