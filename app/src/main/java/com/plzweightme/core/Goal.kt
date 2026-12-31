package com.plzweightme.core

import kotlin.math.abs

/** Works for losing weight, and for gaining it when the goal is above the start. */
data class Goal(val start: Int, val target: Int) {

    fun reached(grams: Int) = if (target <= start) grams <= target else grams >= target

    fun left(grams: Int) = if (reached(grams)) 0 else abs(grams - target)

    /** Whole kilograms from the start toward the goal. */
    fun kilos(grams: Int) = maxOf(0, if (target <= start) start - grams else grams - start) / 1000

    /** 0 to 100. Rounded down, so it only says 100 when the goal is really reached. */
    fun percent(grams: Int): Int = when {
        reached(grams) -> 100
        start == target -> 0
        else -> ((start - grams) * 100L / (start - target)).coerceIn(0, 99).toInt()
    }

    /** If a change in grams leads away from the goal. Less than what is shown doesn't count. */
    fun isAway(change: Double) = abs(change) >= 5 && (change > 0) == (target <= start)
}
