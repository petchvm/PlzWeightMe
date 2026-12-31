package com.plzweightme

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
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
import com.plzweightme.core.perMonth
import com.plzweightme.core.text
import com.plzweightme.ui.ChartView
import com.plzweightme.ui.EntryDialog
import com.plzweightme.ui.Importer
import com.plzweightme.ui.askToPost
import com.plzweightme.ui.clock
import com.plzweightme.ui.deleteWeights
import com.plzweightme.ui.fitScreen
import com.plzweightme.ui.shareCard
import com.plzweightme.ui.show
import com.plzweightme.ui.stats
import java.time.LocalDate
import java.time.LocalTime

class MainActivity : Activity() {

    private val importer = Importer(this) { show() }
    private val history = History()
    private var allDays = emptyList<Day>()
    private var everything = false
    private var everyMonth = false

    /** The IDs of the weights picked to delete. While there are any, a tap picks another one. */
    private val picked = HashSet<Long>()
    private var postBox: AlertDialog? = null

    /** An [OnBackInvokedCallback], which older phones don't have. */
    private var onBack: Any? = null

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
        everyMonth = saved?.getBoolean("every_month") ?: false
        saved?.getLongArray("picked")?.let { picked.addAll(it.asIterable()) }

        list.addHeaderView(header, null, false)
        list.adapter = history
        list.setOnItemClickListener { _, _, position, _ ->
            (list.getItemAtPosition(position) as? Entry)?.let { if (picked.isEmpty()) edit(it) else pick(it) }
        }
        list.setOnItemLongClickListener { _, _, position, _ ->
            (list.getItemAtPosition(position) as? Entry)?.let { pick(it) } != null
        }
        findViewById<View>(R.id.pick_cancel).setOnClickListener { pickNone() }
        findViewById<View>(R.id.pick_all).setOnClickListener {
            if (picked.size == history.entries.size) pickNone() else pickAll()
        }
        findViewById<View>(R.id.pick_delete).setOnClickListener { askToDelete() }
        findViewById<View>(R.id.undo).setOnClickListener { app.undo.take() }
        findViewById<View>(R.id.settings).setOnClickListener { openSettings() }
        findViewById<View>(R.id.add).setOnClickListener { edit(null) }
        header.findViewById<View>(R.id.set_goal).setOnClickListener {
            openSettings(SettingsActivity.ACTION_GOAL)
        }
        header.findViewById<View>(R.id.import_files).setOnClickListener { importer.pick() }
        month.setOnClickListener { everything = false; showChart() }
        all.setOnClickListener { everything = true; showChart() }
        header.findViewById<View>(R.id.more_months).setOnClickListener {
            everyMonth = !everyMonth
            showStats()
        }
        post.setOnClickListener {
            if (app.prefs.webhook == null) {
                openSettings(SettingsActivity.ACTION_CONNECT)
            } else {
                askToPost()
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
        app.undo.onChange = ::show
        show()
    }

    override fun onStop() {
        app.poster.onChange = null
        app.undo.onChange = null
        super.onStop()
    }

    override fun onDestroy() {
        postBox?.dismiss()
        super.onDestroy()
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putBoolean("everything", everything)
        out.putBoolean("every_month", everyMonth)
        out.putLongArray("picked", picked.toLongArray())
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
        picked.retainAll(history.entries.mapTo(HashSet()) { it.id })
        showTitle()
        showGoal()
        showChart()
        showStats()
        showPost()
        showPicked()
        showUndo()
    }

    private fun pick(entry: Entry) {
        if (!picked.remove(entry.id)) picked.add(entry.id)
        showPicked()
    }

    private fun pickAll() {
        history.entries.mapTo(picked) { it.id }
        showPicked()
    }

    private fun pickNone() {
        picked.clear()
        showPicked()
    }

    private fun showPicked() {
        val picking = picked.isNotEmpty()
        findViewById<View>(R.id.title_bar).show(!picking)
        findViewById<View>(R.id.pick_bar).show(picking)
        findViewById<View>(R.id.actions).show(!picking)
        if (picking) {
            findViewById<TextView>(R.id.picked).text =
                resources.getQuantityString(R.plurals.picked, picked.size, picked.size)
            findViewById<TextView>(R.id.pick_all).setText(
                if (picked.size == history.entries.size) R.string.pick_none else R.string.pick_all,
            )
        }
        history.notifyDataSetChanged()
        backStopsPicking(picking)
    }

    /** The back button leaves picking before it leaves the app. */
    private fun backStopsPicking(yes: Boolean) {
        if (Build.VERSION.SDK_INT < 33 || yes == (onBack != null)) return
        if (yes) {
            val callback = OnBackInvokedCallback { pickNone() }
            onBackInvokedDispatcher.registerOnBackInvokedCallback(
                OnBackInvokedDispatcher.PRIORITY_DEFAULT, callback,
            )
            onBack = callback
        } else {
            onBackInvokedDispatcher.unregisterOnBackInvokedCallback(onBack as OnBackInvokedCallback)
            onBack = null
        }
    }

    // Only phones before Android 13 still call this. The others use the callback above.
    @SuppressLint("GestureBackNavigation")
    @Deprecated("The replacement needs a library")
    override fun onBackPressed() {
        @Suppress("DEPRECATION")
        if (picked.isEmpty()) super.onBackPressed() else pickNone()
    }

    private fun askToDelete() {
        val entries = history.entries.filter { it.id in picked }
        val first = entries.minOf { it.at }.toLocalDate().text()
        val last = entries.maxOf { it.at }.toLocalDate().text()
        AlertDialog.Builder(this)
            .setTitle(resources.getQuantityString(R.plurals.delete_many, entries.size, entries.size))
            .setMessage(
                if (entries.size == 1) {
                    "${Kg.text(entries[0].grams)}, $first"
                } else {
                    getString(R.string.delete_range, first, last)
                },
            )
            .setPositiveButton(R.string.delete) { _, _ ->
                picked.clear()
                deleteWeights(entries)
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showUndo() {
        findViewById<View>(R.id.undo_bar).show(app.undo.text != null)
        findViewById<TextView>(R.id.undo_text).text = app.undo.text
    }

    private fun showStats() {
        header.findViewById<View>(R.id.stats_card).show(allDays.isNotEmpty())
        val stats = resources.stats(allDays, app.prefs.goal(history.entries), LocalDate.now())
        header.findViewById<ViewGroup>(R.id.stats).show(stats)

        val months = allDays.perMonth()
        val shown = if (everyMonth) months else months.take(FEW_MONTHS)
        header.findViewById<ViewGroup>(R.id.months).show(resources.stats(shown))
        header.findViewById<TextView>(R.id.more_months).apply {
            show(months.size > FEW_MONTHS)
            text = if (everyMonth) getString(R.string.months_few) else getString(R.string.months_all, months.size)
        }
    }

    /** The date, and the time if it is known. Some files only have the date. */
    private fun Entry.moment() = listOfNotNull(
        at.toLocalDate().text(), at.toLocalTime().takeIf { it != LocalTime.MIDNIGHT }?.let { clock(it) },
    )

    private fun showGoal() {
        val latest = history.entries.firstOrNull()
        header.findViewById<View>(R.id.empty).show(latest == null)
        header.findViewById<View>(R.id.goal_card).show(latest != null)
        header.findViewById<View>(R.id.history_title).show(latest != null)
        if (latest == null) return

        header.text(R.id.latest, Kg.text(latest.grams))
        header.text(R.id.latest_when, latest.moment().joinToString(", "))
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

    /** Null after saying [nothing], if there is no weight from the last 7 days. */
    private fun card(nothing: Int): Post? {
        val entries = app.store.all()
        val post = Post.of(entries, app.prefs.goal(entries), LocalDate.now())
        if (post == null) Toast.makeText(this, nothing, Toast.LENGTH_LONG).show()
        return post
    }

    private fun askToPost() {
        // Two quick taps shouldn't ask twice.
        if (postBox?.isShowing == true) return
        val post = card(R.string.post_nothing) ?: return
        postBox = askToPost(post) { app.poster.post(post) }
    }

    private fun share() {
        val post = card(R.string.share_nothing) ?: return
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
            val moment = entry.moment()
            view.text(R.id.entry_date, moment[0])
            view.text(R.id.entry_time, moment.getOrNull(1).orEmpty())
            view.findViewById<View>(R.id.entry_time).show(moment.size > 1)
            view.findViewById<View>(R.id.entry_check).show(picked.isNotEmpty())
            // Shows the check mark, and tells people who can't see it.
            view.isActivated = entry.id in picked
            view.isSelected = entry.id in picked
            view.text(R.id.entry_weight, Kg.text(entry.grams))
            return view
        }
    }

    companion object {
        const val ACTION_ADD = "com.plzweightme.ADD"
        private const val FEW_MONTHS = 3
    }
}
