package com.plzweightme.background

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.os.Handler
import com.plzweightme.R
import com.plzweightme.app
import com.plzweightme.core.Discord
import com.plzweightme.core.Post
import com.plzweightme.core.Times
import com.plzweightme.core.text
import com.plzweightme.text
import com.plzweightme.ui.Card
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * The weekly post. An alarm marks the moment, and then a job sends it as soon as there is internet.
 * The due time is only moved on after the post is dealt with, so a week isn't lost if the phone is
 * off or offline at that moment.
 */
object Weekly {
    private const val JOB = 1

    /** After a change to the settings, which makes the old due time meaningless. */
    fun replan(context: Context) {
        context.app.prefs.weeklyDue = null
        plan(context)
    }

    fun plan(context: Context) {
        val prefs = context.app.prefs
        val jobs = context.getSystemService(JobScheduler::class.java)
        if (!prefs.weeklyOn || prefs.webhook == null) {
            prefs.weeklyDue = null
            Alarms.cancel(context, Alarms.WEEKLY)
            jobs.cancel(JOB)
            return
        }
        val now = LocalDateTime.now()
        val due = prefs.weeklyDue
            ?: Times.nextWeekly(now, prefs.weeklyDay, prefs.weeklyTime).also { prefs.weeklyDue = it }
        if (due > now) {
            jobs.cancel(JOB)
            Alarms.set(context, Alarms.WEEKLY, due)
        } else if (jobs.getPendingJob(JOB) == null) {
            jobs.schedule(
                JobInfo.Builder(JOB, ComponentName(context, WeeklyJob::class.java))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setBackoffCriteria(10 * 60_000L, JobInfo.BACKOFF_POLICY_EXPONENTIAL)
                    .setPersisted(true)
                    .build(),
            )
        }
    }

    /** Returns false if it should be tried again later. */
    fun send(context: Context): Boolean {
        val prefs = context.app.prefs
        val now = LocalDateTime.now()
        val link = prefs.webhook
        val due = prefs.weeklyDue?.takeIf { it <= now }?.let { Times.newestDue(it, now) }
        if (!prefs.weeklyOn || link == null || due == null) return true

        // Ends on the day it was due, even when it is sent later.
        val entries = context.app.store.all()
        val post = Post.of(entries, prefs.goal(entries), due.toLocalDate())
        val news = if (post == null) {
            R.string.weekly_nothing
        } else {
            val answer = Discord.send(link, prefs.thread, post.json, Card.png(post)).answer
            if (answer == Discord.Answer.TRY_LATER) return false
            if (answer != Discord.Answer.DONE) Notes.weeklyFailed(context, answer.text())
            answer.text()
        }
        prefs.weeklyNews = "${LocalDate.now().text()}: ${context.getString(news)}"
        // The settings may have been changed while this was busy.
        if (prefs.weeklyDue?.let { it <= now } == true) prefs.weeklyDue = null
        return true
    }
}

class WeeklyJob : JobService() {

    override fun onStartJob(job: JobParameters): Boolean {
        Thread {
            val done = Weekly.send(this)
            jobFinished(job, !done)
            if (done) Handler(mainLooper).post { Weekly.plan(this) }
        }.start()
        return true
    }

    /** True means try again, for example when the connection was lost. */
    override fun onStopJob(job: JobParameters) = true
}
