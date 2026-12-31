package com.plzweightme.background

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import java.time.LocalDateTime
import java.time.ZoneId

object Alarms {
    const val REMIND = "com.plzweightme.REMIND"
    const val WEEKLY = "com.plzweightme.WEEKLY"

    /** Replaces an earlier alarm for the same [action]. */
    fun set(context: Context, action: String, at: LocalDateTime) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val time = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val intent = intent(context, action)
        if (Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, intent)
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, intent)
        }
    }

    fun cancel(context: Context, action: String) =
        context.getSystemService(AlarmManager::class.java).cancel(intent(context, action))

    private fun intent(context: Context, action: String) = PendingIntent.getBroadcast(
        context, 0, Intent(context, AlarmReceiver::class.java).setAction(action),
        PendingIntent.FLAG_IMMUTABLE,
    )
}

/**
 * Wakes the app for an alarm, and when the phone restarts or its clock changes, because alarms
 * don't survive that. The app plans its alarms whenever it starts, but it may already be running.
 */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Alarms.REMIND) Reminder.fire(context)
        Reminder.plan(context)
        Weekly.plan(context)
    }
}
