package com.plzweightme.core

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

/** Weights as people read and type them: kilograms with one or two decimals. */
object Kg {
    private const val LEAST = 20_000
    private const val MOST = 400_000

    /** Like 85.45, and 85.4 or 85.0 when there is nothing more to say. */
    fun number(grams: Double): String {
        val hundredths = (abs(grams) / 10).roundToLong()
        val sign = if (grams < 0 && hundredths > 0) "-" else ""
        val decimals = "%02d".format(Locale.ROOT, hundredths % 100).removeSuffix("0")
        return "$sign${hundredths / 100}.$decimals"
    }

    fun number(grams: Int) = number(grams.toDouble())

    fun text(grams: Double) = number(grams) + " kg"

    fun text(grams: Int) = text(grams.toDouble())

    /** Like "+0.65 kg" or "-0.4 kg". */
    fun change(grams: Double): String {
        val number = number(grams)
        val sign = if (number.startsWith("-") || number == "0.0") "" else "+"
        return "$sign$number kg"
    }

    /** Grams, or null if this can't be a body weight. Takes 85.45 as well as 85,45. */
    fun parse(typed: String): Int? {
        val clean = typed.trim().replace(',', '.')
        if (!clean.matches(Regex("""\d{1,3}(\.\d*)?"""))) return null
        return grams(BigDecimal(clean.trimEnd('.')).movePointRight(3))
    }

    /** Rounded to two decimals of a kilogram, or null if this can't be a body weight. */
    fun grams(exact: BigDecimal): Int? = exact.movePointLeft(3)
        .setScale(2, RoundingMode.HALF_UP)
        .movePointRight(3)
        .takeIf { it >= BigDecimal(LEAST) && it <= BigDecimal(MOST) }
        ?.toInt()
}

/** Like "Thu 31 Dec 2026". */
fun LocalDate.text(): String = format(FULL)

/** Like "31 Dec". */
fun LocalDate.short(): String = format(SHORT)

private val FULL = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.ENGLISH)
private val SHORT = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
