package com.plzweightme.ui

import android.content.res.Resources
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.plzweightme.R
import com.plzweightme.core.Day
import com.plzweightme.core.Goal
import com.plzweightme.core.Kg
import com.plzweightme.core.Month
import com.plzweightme.core.Pace
import com.plzweightme.core.Streak
import com.plzweightme.core.text
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

/** One line in the statistics. */
class Stat(val name: String, val value: String, val note: String? = null)

fun Resources.stats(days: List<Day>, goal: Goal?, today: LocalDate): List<Stat> {
    val latest = days.lastOrNull() ?: return emptyList()
    val lowest = days.minBy { it.grams }
    val highest = days.maxBy { it.grams }
    val streak = Streak(days, today)
    val pace = Pace.of(days, today)
    return listOfNotNull(
        if (pace == null) {
            Stat(getString(R.string.pace), getString(R.string.pace_unknown), getString(R.string.pace_needs))
        } else {
            Stat(getString(R.string.pace), Kg.change(pace.perWeek), getString(R.string.pace_note))
        },
        if (pace == null || goal == null || goal.reached(latest.grams)) {
            null
        } else {
            val day = pace.goalDay(goal)
            Stat(
                getString(R.string.goal_day),
                day?.format(DAY) ?: getString(R.string.pace_unknown),
                getString(if (day == null) R.string.goal_day_never else R.string.goal_day_note),
            )
        },
        Stat(
            getString(R.string.since_start),
            Kg.change((latest.grams - (goal?.start ?: days.first().grams)).toDouble()),
        ),
        Stat(getString(R.string.lowest), Kg.text(lowest.grams), lowest.date.text()),
        Stat(getString(R.string.highest), Kg.text(highest.grams), highest.date.text()),
        Stat(
            getString(R.string.streak),
            getQuantityString(R.plurals.days, streak.current, streak.current),
            getString(R.string.streak_longest, getQuantityString(R.plurals.days, streak.longest, streak.longest)),
        ),
        Stat(getString(R.string.this_month), getString(R.string.days_of, streak.thisMonth, today.dayOfMonth)),
    )
}

fun Resources.stats(months: List<Month>): List<Stat> = months.map {
    val change = it.change
    Stat(
        it.month.format(MONTH),
        Kg.text(it.average),
        when {
            change == null -> null
            abs(change) < 5 -> getString(R.string.month_same)
            else -> getString(R.string.month_change, Kg.change(change))
        },
    )
}

/** Replaces the lines in this group. */
fun ViewGroup.show(stats: List<Stat>) {
    while (childCount > stats.size) removeViewAt(childCount - 1)
    while (childCount < stats.size) LayoutInflater.from(context).inflate(R.layout.stat, this)
    for ((i, stat) in stats.withIndex()) {
        val line = getChildAt(i)
        line.findViewById<TextView>(R.id.stat_name).text = stat.name
        line.findViewById<TextView>(R.id.stat_value).text = stat.value
        line.findViewById<TextView>(R.id.stat_note).apply {
            text = stat.note
            visibility = if (stat.note == null) View.GONE else View.VISIBLE
        }
    }
}

private val DAY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
private val MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)
