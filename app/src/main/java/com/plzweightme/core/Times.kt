package com.plzweightme.core

import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters

/** When the reminder and the weekly post are due. */
object Times {

    fun nextDaily(now: LocalDateTime, time: LocalTime): LocalDateTime {
        val today = now.toLocalDate().atTime(time)
        return if (today > now) today else today.plusDays(1)
    }

    fun nextWeekly(now: LocalDateTime, day: DayOfWeek, time: LocalTime): LocalDateTime {
        val next = now.toLocalDate().with(TemporalAdjusters.nextOrSame(day)).atTime(time)
        return if (next > now) next else next.plusWeeks(1)
    }

    /** After a long time switched off, only the newest missed week is worth posting. */
    fun newestDue(due: LocalDateTime, now: LocalDateTime): LocalDateTime {
        var newest = due
        while (newest.plusWeeks(1) <= now) newest = newest.plusWeeks(1)
        return newest
    }
}
