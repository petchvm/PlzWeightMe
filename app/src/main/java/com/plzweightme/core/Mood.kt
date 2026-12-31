package com.plzweightme.core

import java.time.LocalDate

/** How things are going, as a face. */
enum class Mood(val face: String) {
    /** Nothing logged yet. */
    NEW("(o´ω`o)ﾉ"),

    /** Begging for today's weight. */
    WAITING("(｡•́︿•̀｡)"),
    HAPPY("(ﾉ◕ヮ◕)ﾉ"),

    /** The week went the wrong way, which calls for courage and not for a sad face. */
    BRAVE("(ง •_•)ง"),
    PROUD("＼(★^∀^★)／");

    companion object {
        /** For the app itself, which also begs. */
        fun of(entries: List<Entry>, goal: Goal?, today: LocalDate): Mood {
            val latest = entries.maxByOrNull { it.at } ?: return NEW
            if (latest.at.toLocalDate() < today) return WAITING
            return Summary.of(entries, today)?.let { of(it, goal) } ?: HAPPY
        }

        fun of(week: Summary, goal: Goal?): Mood = when {
            goal == null -> HAPPY
            goal.reached(week.latest.grams) -> PROUD
            week.change != null && goal.isAway(week.change) -> BRAVE
            else -> HAPPY
        }
    }
}
