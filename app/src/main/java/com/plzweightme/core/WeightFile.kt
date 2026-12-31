package com.plzweightme.core

import java.math.BigDecimal
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale

/** What weights in a file are measured in. */
enum class Mass(val grams: BigDecimal) {
    KG(BigDecimal(1000)),
    LB(BigDecimal("453.59237"));

    companion object {
        private val WORDS = Regex("""\b(?:(kgs?|kilograms?|kilos?)|(lbs?|pounds?))\b""")

        /** What a text like "weight (kg)" says, or null if it doesn't mention any. */
        fun of(text: String): Mass? {
            val word = WORDS.find(text.lowercase(Locale.ROOT)) ?: return null
            return if (word.groupValues[1].isEmpty()) LB else KG
        }
    }
}

/**
 * The weights in a file from another app or a spreadsheet: CSV, Excel, or the JSON that Fitbit makes.
 * Every app has its own names and order for the columns, so this looks for a date and a weight.
 */
class WeightFile private constructor(
    private val rows: List<Row>,
    private val broken: Int,
    /** What the weights are probably in, when the file doesn't say. */
    val guess: Mass,
) {
    private class Row(val at: LocalDateTime, val number: BigDecimal, val unit: Mass?)

    /** [unread] counts lines that should have held a weight but didn't make sense. */
    class Result(val entries: List<Entry>, val unread: Int)

    /** True if some weights could be in kilograms or in pounds. */
    val unsure = rows.any { it.unit == null }

    /** Takes weights without a unit to be in [unit]. */
    fun entries(unit: Mass = guess): Result {
        val entries = rows.mapNotNull { row ->
            Kg.grams(row.number * (row.unit ?: unit).grams)?.let { Entry(0, row.at, it) }
        }
        return Result(entries, broken + rows.size - entries.size)
    }

    /** Where the parts of a weight are in each line. -1 if there is no such column. */
    private class Columns(
        val date: Int,
        val time: Int,
        val weight: Int,
        val unit: Int,
        val offset: Int,
        val stated: Mass?,
        val size: Int,
    )

    companion object {
        /** For example, Fitbit makes a file for each month. */
        fun join(files: List<WeightFile>) = WeightFile(
            files.flatMap { it.rows }, files.sumOf { it.broken }, files.firstOrNull { it.unsure }?.guess ?: Mass.KG,
        )

        /** [phone] and [zone] help with dates that can be read in more than one way. */
        fun read(bytes: ByteArray, phone: Locale, zone: ZoneId, now: LocalDateTime): WeightFile {
            fun read(tables: List<Table>, guess: Mass = Mass.KG, monthFirst: Boolean? = null) =
                tables.firstNotNullOfOrNull { table ->
                    val dates = Dates(phone, zone, now, table.dayZero, monthFirst)
                    read(table.rows, dates, guess).takeIf { it.rows.isNotEmpty() }
                } ?: WeightFile(emptyList(), 0, guess)

            if (Xlsx.isZip(bytes)) return read(Xlsx.read(bytes))
            val text = Csv.decode(bytes)
            return when (text.trimStart().firstOrNull()) {
                '[', '{' -> read(listOf(fitbit(text)), Mass.LB, monthFirst = true)
                else -> read(Csv.SEPARATORS.map { Table(Csv.read(text, it)) })
            }
        }

        private fun read(rows: List<List<String>>, dates: Dates, guess: Mass): WeightFile {
            // A file can start with other lines, and Fitbit puts more than one table in it.
            val named = rows.map { columns(it) }
            val guessed = if (named.any { it != null && it.weight >= 0 }) null else guessColumns(rows, dates)
            val lines = ArrayList<Pair<List<String>, Columns>>()
            var now = guessed
            var stated: Mass? = null
            for ((i, row) in rows.withIndex()) {
                val columns = named[i]
                val isTitle = row.size == 1 && named.getOrNull(i + 1) != null
                when {
                    guessed == null && columns != null -> now = columns
                    guessed == null && lines.isEmpty() && UNITS.containsMatchIn(row.first()) ->
                        stated = Mass.of(row.first())
                    now != null && now.weight >= 0 && !isTitle -> lines += mend(row, now) to now
                }
            }
            // The first line of a guessed table can be its names, in a language this doesn't know.
            if (guessed != null && dates.read(lines[0].first.cell(guessed.date)) == null) lines.removeAt(0)

            dates.learn(lines.map { (row, columns) -> row.cell(columns.date) })
            var broken = 0
            val found = lines.mapNotNull { (row, columns) ->
                val weight = row.cell(columns.weight)
                // Days without a weight, which some apps list too.
                if (weight.isEmpty() || weight == "null") return@mapNotNull null
                val at = dates.read(row.cell(columns.date), row.cell(columns.time), row.cell(columns.offset))
                val number = number(weight)
                if (at == null || number == null) {
                    broken++
                    return@mapNotNull null
                }
                val unit = Mass.of(weight) ?: Mass.of(row.cell(columns.unit)) ?: columns.stated ?: stated
                Row(at, number, unit)
            }
            return WeightFile(found, broken, guess)
        }

        private fun List<String>.cell(i: Int) = getOrNull(i)?.trim().orEmpty()

        /**
         * WeightLogger doesn't put quotes around "December 31, 2026", which has a comma of its own.
         * Then a line has a cell too many, and this puts the date back together.
         */
        private fun mend(row: List<String>, columns: Columns): List<String> {
            val extra = row.size - columns.size
            if (extra <= 0 || row.takeLast(extra).all { it.isBlank() }) return row
            val end = columns.date + extra + 1
            return row.take(columns.date) + row.subList(columns.date, end).joinToString(",") + row.drop(end)
        }

        /** Null if this line doesn't name the columns. Its weight is -1 if only that is missing. */
        private fun columns(row: List<String>): Columns? {
            val samsung = row.any { it.startsWith(SAMSUNG) }
            val names = row.map { name(it) }
            fun find(wanted: List<String>) = wanted.firstNotNullOfOrNull { name ->
                names.indexOf(name).takeIf { it >= 0 }
            } ?: -1
            val date = find(DATE)
            if (date < 0) return null
            val plain = names.map { it.replace(UNIT_WORDS, "").trim() }
            val weight = WEIGHT.firstNotNullOfOrNull { name -> plain.indexOf(name).takeIf { it >= 0 } } ?: -1
            return Columns(
                date = date,
                time = find(TIME).takeIf { it != date } ?: -1,
                weight = weight,
                unit = find(UNIT),
                // Samsung's times are in UTC, with the time zone next to them.
                offset = if (samsung) find(listOf("time offset")) else -1,
                stated = if (samsung) Mass.KG else names.getOrNull(weight)?.let { Mass.of(it) },
                size = row.size,
            )
        }

        /** "Weight(kg)" becomes "weight kg", and "start_time" becomes "start time". */
        private fun name(cell: String) = cell.removePrefix(SAMSUNG)
            .lowercase(Locale.ROOT)
            .replace(NOT_LETTERS, " ")
            .trim()

        /** For tables without names, or with names in another language. */
        private fun guessColumns(rows: List<List<String>>, dates: Dates): Columns? {
            val body = if (rows.size > 1) rows.drop(1).take(300) else rows
            val columns = (0 until (body.maxOfOrNull { it.size } ?: 0)).filter { i ->
                body.count { it.cell(i).isNotEmpty() } * 2 > body.size
            }
            fun mostly(i: Int, fits: (String) -> Boolean): Boolean {
                val cells = body.map { it.cell(i) }.filter { it.isNotEmpty() }
                return cells.count(fits) >= cells.size * 0.8
            }
            val date = columns.firstOrNull { i -> mostly(i) { dates.read(it) != null } } ?: return null
            val numbers = columns.filter { i -> i != date && mostly(i) { looksLikeWeight(it) } }
            // A table that names its date but no weight is about something else, like steps.
            val isNamed = rows.any { columns(it) != null }
            val weight = numbers.firstOrNull { Mass.of(rows[0].cell(it)) != null }
                ?: numbers.takeUnless { isNamed }?.firstOrNull { i ->
                    // Nobody's weight triples, but the amounts in a bank statement do.
                    val all = body.mapNotNull { number(it.cell(i)) }
                    all.max() < all.min() * BigDecimal(3)
                }
                ?: return null
            return Columns(date, -1, weight, -1, -1, Mass.of(rows[0].cell(weight)), Int.MAX_VALUE)
        }

        private fun looksLikeWeight(cell: String) =
            number(cell)?.let { Kg.grams(it * Mass.KG.grams) ?: Kg.grams(it * Mass.LB.grams) } != null

        private fun number(cell: String): BigDecimal? =
            NUMBER.matchEntire(cell)?.let { BigDecimal(it.groupValues[1].replace(',', '.')) }

        /** Fitbit's list of {"weight": 158.7, "date": "12/31/26", "time": "07:41:12"}. */
        private fun fitbit(text: String): Table {
            val names = listOf("date", "time", "weight")
            val rows = OBJECT.findAll(text).map { one ->
                val values = FIELD.findAll(one.value).associate { it.groupValues[1] to it.groupValues[2] }
                names.map { values[it].orEmpty() }
            }
            return Table(listOf(names) + rows)
        }

        private const val SAMSUNG = "com.samsung.health.weight."

        // The best name first.
        private val DATE = listOf(
            "date", "datetime", "date time", "date and time", "time of measurement", "timestamp", "recorded at",
            "measured at", "measurement date", "measurement time", "date of measurement", "logged at", "start time",
            "start date", "create time", "created at", "day", "time",
        )
        private val TIME = listOf("time", "time of day")
        private val WEIGHT = listOf("weight", "body weight", "bodyweight", "body mass", "average weight")
        private val UNIT = listOf("unit", "units", "weight unit", "weight units")

        private val NOT_LETTERS = Regex("""[^\p{L}]+""")
        private val UNIT_WORDS = Regex("""\b(in )?(kgs?|kilograms?|lbs?|pounds?)\b""")
        private val UNITS = Regex("""(?i)^#?\s*units?\s*[:=]""")
        private val NUMBER = Regex("""(?i)(\d{1,4}(?:[.,]\d+)?)\s*(?:kgs?|lbs?|pounds?|kilograms?)?""")
        private val OBJECT = Regex("""\{[^{}]*\}""")
        private val FIELD = Regex(""""(\w+)"\s*:\s*"?([^",}\r\n]*)""")
    }
}
