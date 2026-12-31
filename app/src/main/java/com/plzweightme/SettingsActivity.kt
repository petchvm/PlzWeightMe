package com.plzweightme

import android.app.Activity
import android.app.AlertDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.text.format.DateFormat
import android.view.View
import android.widget.EditText
import android.widget.Switch
import android.widget.TextView
import com.plzweightme.background.Notes
import com.plzweightme.background.Reminder
import com.plzweightme.background.Weekly
import com.plzweightme.core.Discord
import com.plzweightme.core.Kg
import com.plzweightme.ui.Exporter
import com.plzweightme.ui.Importer
import com.plzweightme.ui.WeightWidget
import com.plzweightme.ui.askText
import com.plzweightme.ui.clock
import com.plzweightme.ui.fitScreen
import com.plzweightme.ui.weightInput
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale

class SettingsActivity : Activity() {

    private val prefs get() = app.prefs
    private val importer = Importer(this) {}
    private val exporter = Exporter(this)

    private val reminder by lazy { findViewById<Switch>(R.id.reminder) }
    private val weekly by lazy { findViewById<Switch>(R.id.weekly) }

    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved)
        setContentView(R.layout.settings)
        fitScreen()

        click(R.id.back) { finish() }
        click(R.id.start_row) {
            askWeight(R.string.start_weight, start(), prefs.target) { prefs.start = it }
        }
        click(R.id.target_row) { askGoal() }
        click(R.id.webhook_row) { askWebhook() }
        click(R.id.thread_row) { askThread() }
        click(R.id.day_row) { askDay() }
        click(R.id.weekly_time_row) {
            askTime(prefs.weeklyTime) {
                prefs.weeklyTime = it
                Weekly.replan(this)
            }
        }
        click(R.id.reminder_time_row) {
            askTime(prefs.reminderTime) {
                prefs.reminderTime = it
                Reminder.plan(this)
            }
        }
        click(R.id.import_row) { importer.pick() }
        click(R.id.export_row) { exporter.ask() }

        reminder.setOnCheckedChangeListener { _, on ->
            if (on == prefs.reminderOn) return@setOnCheckedChangeListener
            prefs.reminderOn = on
            Reminder.plan(this)
            if (on) Notes.ask(this)
            show()
        }
        weekly.setOnCheckedChangeListener { _, on ->
            if (on == prefs.weeklyOn) return@setOnCheckedChangeListener
            prefs.weeklyOn = on
            Weekly.replan(this)
            if (on) Notes.ask(this)
            show()
        }
        if (saved == null && intent.action == ACTION_CONNECT) askWebhook()
        if (saved == null && intent.action == ACTION_GOAL) askGoal()
    }

    override fun onResume() {
        super.onResume()
        show()
    }

    @Deprecated("The replacement needs a library")
    override fun onActivityResult(request: Int, result: Int, data: Intent?) {
        importer.onResult(request, result, data)
        exporter.onResult(request, result, data)
    }

    private fun show() {
        val connected = prefs.webhook != null
        text(R.id.start, start()?.let { Kg.text(it) } ?: getString(R.string.not_set))
        text(R.id.target, prefs.target?.let { Kg.text(it) } ?: getString(R.string.not_set))
        text(R.id.webhook, getString(if (connected) R.string.connected else R.string.not_set))

        show(R.id.thread_row, connected)
        text(R.id.thread, getString(if (prefs.thread == null) R.string.not_set else R.string.set))

        weekly.isEnabled = connected
        weekly.isChecked = connected && prefs.weeklyOn
        text(R.id.day, prefs.weeklyDay.name())
        text(R.id.weekly_time, clock(prefs.weeklyTime))
        show(R.id.day_row, weekly.isChecked)
        show(R.id.weekly_time_row, weekly.isChecked)
        val news = prefs.weeklyNews
        show(R.id.weekly_news, weekly.isChecked && news != null)
        text(R.id.weekly_news, getString(R.string.weekly_last, news))

        reminder.isChecked = prefs.reminderOn
        text(R.id.reminder_time, clock(prefs.reminderTime))
        show(R.id.reminder_time_row, prefs.reminderOn)
        show(R.id.reminder_blocked, prefs.reminderOn && !Notes.allowed(this))
    }

    override fun onRequestPermissionsResult(code: Int, asked: Array<out String>, answers: IntArray) = show()

    /** What progress is measured from: the chosen weight, or else the first one logged. */
    private fun start() = prefs.start ?: app.store.all().lastOrNull()?.grams

    private fun askGoal() = askWeight(R.string.goal_weight, prefs.target, start()) { prefs.target = it }

    private fun askWeight(title: Int, now: Int?, other: Int?, save: (Int) -> Unit) =
        askText(title, now?.let(Kg::number).orEmpty(), setUp = { weightInput() }) { typed ->
            val grams = Kg.parse(typed) ?: return@askText R.string.weight_invalid
            // Progress can't be measured without a distance.
            if (grams == other) return@askText R.string.goal_same
            save(grams)
            // The face on it depends on the goal.
            WeightWidget.update(this)
            show()
            null
        }

    private fun askWebhook() = askText(
        R.string.webhook,
        prefs.webhook.orEmpty(),
        R.string.webhook_help,
        remove = if (prefs.webhook == null) null else ({ saveWebhook(null) }),
        setUp = { linkInput() },
    ) { typed ->
        val link = typed.trim()
        if (!Discord.isLink(link)) return@askText R.string.webhook_invalid
        saveWebhook(link)
        null
    }

    private fun askThread() = askText(
        R.string.thread,
        prefs.thread.orEmpty(),
        R.string.thread_help,
        remove = if (prefs.thread == null) null else ({ saveThread(null) }),
        setUp = { linkInput() },
    ) { typed ->
        val id = Discord.threadId(typed.trim()) ?: return@askText R.string.thread_invalid
        saveThread(id)
        null
    }

    private fun saveThread(id: String?) {
        prefs.thread = id
        show()
    }

    private fun EditText.linkInput() {
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        maxLines = 4
        setHorizontallyScrolling(false)
    }

    private fun saveWebhook(link: String?) {
        prefs.webhook = link
        if (link == null) {
            prefs.thread = null
            prefs.weeklyOn = false
        }
        Weekly.plan(this)
        show()
    }

    private fun askDay() {
        val days = DayOfWeek.entries
        AlertDialog.Builder(this)
            .setTitle(R.string.day)
            .setSingleChoiceItems(days.map { it.name() }.toTypedArray(), prefs.weeklyDay.ordinal) { box, i ->
                prefs.weeklyDay = days[i]
                Weekly.replan(this)
                show()
                box.dismiss()
            }
            .show()
    }

    private fun askTime(now: LocalTime, save: (LocalTime) -> Unit) = TimePickerDialog(
        this,
        { _, hour, minute ->
            save(LocalTime.of(hour, minute))
            show()
        },
        now.hour, now.minute, DateFormat.is24HourFormat(this),
    ).show()

    private fun DayOfWeek.name() = getDisplayName(TextStyle.FULL, Locale.ENGLISH)

    private fun click(id: Int, action: () -> Unit) =
        findViewById<View>(id).setOnClickListener { action() }

    private fun text(id: Int, text: String) {
        findViewById<TextView>(id).text = text
    }

    private fun show(id: Int, yes: Boolean) {
        findViewById<View>(id).visibility = if (yes) View.VISIBLE else View.GONE
    }

    companion object {
        const val ACTION_CONNECT = "com.plzweightme.CONNECT"
        const val ACTION_GOAL = "com.plzweightme.GOAL"
    }
}
