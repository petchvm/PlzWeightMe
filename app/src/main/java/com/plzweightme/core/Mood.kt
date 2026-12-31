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

    /** The goal or a milestone. */
    PROUD("＼(★^∀^★)／");

    companion object {
        /** For the app itself, which also begs. */
        fun of(entries: List<Entry>, goal: Goal?, today: LocalDate): Mood {
            val latest = entries.maxByOrNull { it.at } ?: return NEW
            if (latest.at.toLocalDate() < today) return WAITING
            val week = Summary.of(entries, today) ?: return HAPPY
            return of(week, goal, Milestone.of(entries.perDay(), week, goal))
        }

        fun of(week: Summary, goal: Goal?, milestone: String?): Mood = when {
            milestone != null -> PROUD
            goal == null -> HAPPY
            goal.reached(week.latest.grams) -> PROUD
            week.change != null && goal.isAway(week.change) -> BRAVE
            else -> HAPPY
        }
    }
}
