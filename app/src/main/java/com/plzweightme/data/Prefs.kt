package com.plzweightme.data

import android.content.Context
import android.content.SharedPreferences
import com.plzweightme.core.Entry
import com.plzweightme.core.Goal
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime

class Prefs(context: Context) {

    /** Backed up, and copied to a new phone. */
    private val user = context.getSharedPreferences("user", Context.MODE_PRIVATE)

    /**
     * Stays on this phone. Anyone with the webhook link can post to the channel, and two phones
     * should never both send the weekly post.
     */
    private val phone = context.getSharedPreferences("phone", Context.MODE_PRIVATE)

    /** In grams, or null to start from the first logged weight. */
    var start: Int?
        get() = user.grams("start")
        set(value) = user.edit().putInt("start", value ?: 0).apply()

    /** In grams, or null until it is chosen. */
    var target: Int?
        get() = user.grams("target")
        set(value) = user.edit().putInt("target", value ?: 0).apply()

    fun goal(entries: List<Entry>): Goal? {
        val target = target ?: return null
        val start = start ?: entries.minByOrNull { it.at }?.grams ?: return null
        return Goal(start, target)
    }

    var reminderOn: Boolean
        get() = phone.getBoolean("reminder_on", false)
        set(value) = phone.edit().putBoolean("reminder_on", value).apply()

    var reminderTime: LocalTime
        get() = user.time("reminder_time", LocalTime.of(8, 0))
        set(value) = user.edit().putString("reminder_time", "$value").apply()

    var webhook: String?
        get() = phone.getString("webhook", null)
        set(value) = phone.edit().putString("webhook", value).apply()

    /** The ID of the thread to post in, or null for the channel itself. */
    var thread: String?
        get() = phone.getString("thread", null)
        set(value) = phone.edit().putString("thread", value).apply()

    var weeklyOn: Boolean
        get() = phone.getBoolean("weekly_on", false)
        set(value) = phone.edit().putBoolean("weekly_on", value).apply()

    var weeklyDay: DayOfWeek
        get() = DayOfWeek.of(user.getInt("weekly_day", DayOfWeek.SUNDAY.value))
        set(value) = user.edit().putInt("weekly_day", value.value).apply()

    var weeklyTime: LocalTime
        get() = user.time("weekly_time", LocalTime.of(20, 0))
        set(value) = user.edit().putString("weekly_time", "$value").apply()

    /** When the next weekly post is due. In the past while one is still waiting to be sent. */
    var weeklyDue: LocalDateTime?
        get() = phone.getString("weekly_due", null)?.let(LocalDateTime::parse)
        set(value) = phone.edit().putString("weekly_due", value?.toString()).apply()

    /** How the last weekly post went, to show in the settings. */
    var weeklyNews: String?
        get() = phone.getString("weekly_news", null)
        set(value) = phone.edit().putString("weekly_news", value).apply()

    private fun SharedPreferences.grams(key: String) = getInt(key, 0).takeIf { it > 0 }

    private fun SharedPreferences.time(key: String, standard: LocalTime) =
        getString(key, null)?.let(LocalTime::parse) ?: standard
}
