package com.plzweightme.background

import android.Manifest
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.plzweightme.MainActivity
import com.plzweightme.R

/** The notifications: a nudge to log, and word of a weekly post that failed. */
object Notes {
    private const val REMINDER = "reminder"
    private const val DISCORD = "discord"

    fun createChannels(context: Context) = manager(context).createNotificationChannels(
        listOf(
            NotificationChannel(
                REMINDER, context.getString(R.string.reminder), NotificationManager.IMPORTANCE_DEFAULT,
            ),
            NotificationChannel(
                DISCORD, context.getString(R.string.weekly), NotificationManager.IMPORTANCE_DEFAULT,
            ),
        ),
    )

    fun remind(context: Context) = show(
        context, REMINDER, R.string.remind_title, R.string.remind_text,
        Intent(context, MainActivity::class.java).setAction(MainActivity.ACTION_ADD),
    )

    fun clearReminder(context: Context) = manager(context).cancel(REMINDER, 0)

    fun weeklyFailed(context: Context, why: Int) = show(
        context, DISCORD, R.string.weekly_failed, why, Intent(context, MainActivity::class.java),
    )

    /** Android 13 and newer only show notifications after asking. */
    fun ask(activity: Activity) {
        if (Build.VERSION.SDK_INT >= 33 && !allowed(activity)) {
            activity.requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 0)
        }
    }

    fun allowed(context: Context) = manager(context).areNotificationsEnabled()

    private fun show(context: Context, channel: String, title: Int, text: Int, open: Intent) {
        val tap = PendingIntent.getActivity(
            context, 0, open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val note = Notification.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_note)
            .setColor(context.getColor(R.color.accent))
            .setContentTitle(context.getString(title))
            .setContentText(context.getString(text))
            .setStyle(Notification.BigTextStyle())
            .setContentIntent(tap)
            .setAutoCancel(true)
            .build()
        manager(context).notify(channel, 0, note)
    }

    private fun manager(context: Context) = context.getSystemService(NotificationManager::class.java)
}
