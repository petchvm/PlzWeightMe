package com.plzweightme.core

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs

/** What a post says. The app draws it as a card, and Discord gets that as a picture. */
class Post private constructor(week: Summary, allDays: List<Day>, goal: Goal?) {

    val weight = Kg.number(week.latest.grams)

    /** The day of the post. Also says when the weight is from, if that was earlier. */
    val date = week.to.text() +
        if (week.latest.date == week.to) "" else " (weighed ${week.latest.date.short()})"

    /** Something to celebrate, like "3 kg lost!", or null. */
    val milestone = Milestone.of(allDays, week, goal)

    val face = Mood.of(week, goal, milestone).face

    /** How the average moved since the week before, like "+0.65 kg". */
    val change: String? = week.change?.let(Kg::change)

    val reached = goal != null && goal.reached(week.latest.grams)

    /** The banner says so already in the week it happens. */
    val showsReached = reached && milestone == null

    /** If the change is good news, or null if there is nothing to say about it. */
    val good: Boolean? = when {
        goal == null || reached || week.change == null || abs(week.change) < 5 -> null
        else -> !goal.isAway(week.change)
    }

    /** Like "5.05 kg". */
    val left: String? = if (goal == null || reached) null else Kg.text(goal.left(week.latest.grams))

    val chartEnd: LocalDate = week.to

    /** 30 days back, or less if the first weight was logged after that. */
    val chartStart: LocalDate = maxOf(chartEnd.minusDays(29), allDays.first().date)

    val chart = allDays.filter { it.date in chartStart..chartEnd }

    val chartName = "last ${ChronoUnit.DAYS.between(chartStart, chartEnd) + 1} days"

    /** For people who can't see the picture. */
    val words = listOfNotNull(
        "$weight kg on $date",
        change?.let { "$it weekly average" },
        left?.let { "$it to go" },
        milestone ?: if (reached) Milestone.GOAL else null,
    ).joinToString(". ")

    val json = """{"allowed_mentions":{"parse":[]},""" +
        """"attachments":[{"id":0,"filename":"$FILE","description":"$words"}]}"""

    companion object {
        const val FILE = "weight.png"

        /** Null if nothing was logged in the 7 days ending on [to]. */
        fun of(entries: List<Entry>, goal: Goal?, to: LocalDate): Post? =
            Summary.of(entries, to)?.let { Post(it, entries.perDay(), goal) }
    }
}
