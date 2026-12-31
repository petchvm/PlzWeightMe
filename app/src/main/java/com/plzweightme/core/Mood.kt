package com.plzweightme.core

import java.time.LocalDate

/** How things are going, which picks the face next to the app's name. */
enum class Mood {
    /** Nothing logged yet. */
    NEW,

    /** Begging for today's weight. */
    WAITING,
    HAPPY,

    /** The week went the wrong way, which calls for courage and not for a sad face. */
    BRAVE,
    PROUD;

    companion object {
        fun of(entries: List<Entry>, goal: Goal?, today: LocalDate): Mood {
            val latest = entries.maxByOrNull { it.at } ?: return NEW
            if (latest.at.toLocalDate() < today) return WAITING
            if (goal == null) return HAPPY
            if (goal.reached(latest.grams)) return PROUD
            val change = Summary.of(entries, today)?.change
            return if (change != null && goal.isAway(change)) BRAVE else HAPPY
        }
    }
}
