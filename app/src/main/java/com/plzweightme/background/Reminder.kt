package com.plzweightme.background

import android.content.Context
import com.plzweightme.app
import com.plzweightme.core.Times
import java.time.LocalDate
import java.time.LocalDateTime

/** The daily nudge, only on days without a weight. */
object Reminder {

    fun plan(context: Context) {
        val prefs = context.app.prefs
        if (prefs.reminderOn) {
            Alarms.set(context, Alarms.REMIND, Times.nextDaily(LocalDateTime.now(), prefs.reminderTime))
        } else {
            Alarms.cancel(context, Alarms.REMIND)
        }
    }

    fun fire(context: Context) {
        if (context.app.prefs.reminderOn && !context.app.store.hasAny(LocalDate.now())) {
            Notes.remind(context)
        }
    }
}
