package com.plzweightme

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.ListView
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import com.plzweightme.background.Notes
import com.plzweightme.core.Day
import com.plzweightme.core.Entry
import com.plzweightme.core.Goal
import com.plzweightme.core.Kg
import com.plzweightme.core.Mood
import com.plzweightme.core.Post
import com.plzweightme.core.Summary
import com.plzweightme.core.perDay
import com.plzweightme.core.text
import com.plzweightme.ui.ChartView
import com.plzweightme.ui.EntryDialog
import com.plzweightme.ui.Importer
import com.plzweightme.ui.clock
import com.plzweightme.ui.fitScreen
import com.plzweightme.ui.shareCard
import java.time.LocalDate

class MainActivity : Activity() {

    private val importer = Importer(this) { show() }
    private val history = History()
    private var allDays = emptyList<Day>()
    private var everything = false

    private val header by lazy { layoutInflater.inflate(R.layout.header, list, false) }
    private val title by lazy { findViewById<TextView>(R.id.title) }
    private val list by lazy { findViewById<ListView>(R.id.list) }
    private val post by lazy { findViewById<Button>(R.id.post) }
    private val share by lazy { findViewById<View>(R.id.share) }
    private val chart by lazy { header.findViewById<ChartView>(R.id.chart) }
    private val month by lazy { header.findViewById<Button>(R.id.month) }
    private val all by lazy { header.findViewById<Button>(R.id.all) }

    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved)
        setContentView(R.layout.main)
        fitScreen()
        everything = saved?.getBoolean("everything") ?: false

        list.addHeaderView(header, null, false)
        list.adapter = history
        list.setOnItemClickListener { _, _, position, _ ->
            (list.getItemAtPosition(position) as? Entry)?.let { edit(it) }
        }
        findViewById<View>(R.id.settings).setOnClickListener { openSettings() }
        findViewById<View>(R.id.add).setOnClickListener { edit(null) }
        header.findViewById<View>(R.id.set_goal).setOnClickListener {
            openSettings(SettingsActivity.ACTION_GOAL)
        }
        header.findViewById<View>(R.id.import_csv).setOnClickListener { importer.pick() }
        month.setOnClickListener { everything = false; showChart() }
        all.setOnClickListener { everything = true; showChart() }
        post.setOnClickListener {
            if (app.prefs.webhook == null) {
                openSettings(SettingsActivity.ACTION_CONNECT)
            } else {
                app.poster.post()
            }
        }
        share.setOnClickListener { share() }
        if (saved == null) openAsked(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openAsked(intent)
    }

    /** The reminder leads straight to typing the weight. */
    private fun openAsked(intent: Intent) {
        if (intent.action == ACTION_ADD) edit(null)
    }

    override fun onStart() {
        super.onStart()
        app.poster.onChange = ::showPost
        show()
    }

    override fun onStop() {
        app.poster.onChange = null
        super.onStop()
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putBoolean("everything", everything)
    }

    @Deprecated("The replacement needs a library")
    override fun onActivityResult(request: Int, result: Int, data: Intent?) =
        importer.onResult(request, result, data)

    private fun openSettings(ask: String? = null) =
        startActivity(Intent(this, SettingsActivity::class.java).setAction(ask))

    private fun edit(entry: Entry?) {
        EntryDialog(this, entry, history.entries.firstOrNull()) {
            if (app.store.hasAny(LocalDate.now())) Notes.clearReminder(this)
            show()
        }.show()
    }

    private fun show() {
        history.entries = app.store.all()
        allDays = history.entries.perDay()
        showTitle()
        showGoal()
        showChart()
        showPost()
    }

    private fun showGoal() {
        val latest = history.entries.firstOrNull()
        header.findViewById<View>(R.id.empty).show(latest == null)
        header.findViewById<View>(R.id.goal_card).show(latest != null)
        header.findViewById<View>(R.id.history_title).show(latest != null)
        if (latest == null) return

        header.text(R.id.latest, Kg.text(latest.grams))
        header.text(R.id.latest_when, "${latest.at.toLocalDate().text()}, ${clock(latest.at.toLocalTime())}")
        showProgress(app.prefs.goal(history.entries), latest.grams)

        val week = Summary.of(history.entries, LocalDate.now())
        val change = week?.change
        header.text(
            R.id.week,
            when {
                week == null -> getString(R.string.week_empty)
                change == null -> getString(R.string.week_first, Kg.text(week.average))
                else -> getString(R.string.week, Kg.text(week.average), Kg.change(change))
            },
        )
    }

    private fun showProgress(goal: Goal?, grams: Int) {
        header.findViewById<View>(R.id.set_goal).show(goal == null)
        header.findViewById<View>(R.id.goal_progress).show(goal != null)
        if (goal == null) return
        val percent = goal.percent(grams)
        header.findViewById<ProgressBar>(R.id.progress).progress = percent
        header.text(
            R.id.left,
            if (goal.reached(grams)) {
                getString(R.string.goal_reached)
            } else {
                getString(R.string.goal_left, Kg.text(goal.left(grams)), percent)
            },
        )
        header.text(R.id.goal_start, Kg.text(goal.start))
        header.text(R.id.goal_target, Kg.text(goal.target))
    }

    private fun showTitle() {
        val mood = Mood.of(history.entries, app.prefs.goal(history.entries), LocalDate.now())
        title.text = listOf(getString(R.string.app_name), mood.face).joinToString(" ")
    }

    private fun showChart() {
        val newest = allDays.lastOrNull()?.date
        val shown = when {
            newest == null -> emptyList()
            everything -> allDays
            else -> allDays.filter { it.date > newest.minusDays(30) }
        }
        // One point doesn't make a line.
        header.findViewById<View>(R.id.chart_card).show(allDays.size > 1)
        chart.show(shown)
        month.isActivated = !everything
        all.isActivated = everything
        month.isSelected = !everything
        all.isSelected = everything
    }

    private fun share() {
        val entries = app.store.all()
        val post = Post.of(entries, app.prefs.goal(entries), LocalDate.now())
        if (post == null) {
            Toast.makeText(this, R.string.share_nothing, Toast.LENGTH_LONG).show()
            return
        }
        share.isEnabled = false
        shareCard(post) { share.isEnabled = true }
    }

    private fun showPost() {
        share.show(history.entries.isNotEmpty())
        post.isEnabled = !app.poster.busy
        post.setText(
            when {
                app.poster.busy -> R.string.posting
                app.prefs.webhook == null -> R.string.connect
                else -> R.string.post
            },
        )
    }

    private fun View.show(yes: Boolean) {
        visibility = if (yes) View.VISIBLE else View.GONE
    }

    private fun View.text(id: Int, text: String) {
        findViewById<TextView>(id).text = text
    }

    private inner class History : BaseAdapter() {
        var entries = emptyList<Entry>()
            set(value) {
                field = value
                notifyDataSetChanged()
            }

        override fun getCount() = entries.size
        override fun getItem(position: Int) = entries[position]
        override fun getItemId(position: Int) = entries[position].id

        override fun getView(position: Int, old: View?, parent: ViewGroup): View {
            val view = old ?: LayoutInflater.from(parent.context).inflate(R.layout.entry, parent, false)
            val entry = entries[position]
            view.text(R.id.entry_date, entry.at.toLocalDate().text())
            view.text(R.id.entry_time, clock(entry.at.toLocalTime()))
            view.text(R.id.entry_weight, Kg.text(entry.grams))
            return view
        }
    }

    companion object {
        const val ACTION_ADD = "com.plzweightme.ADD"
    }
}
