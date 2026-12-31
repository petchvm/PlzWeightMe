package com.plzweightme.ui

import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.text.format.DateFormat
import android.widget.Button
import android.widget.EditText
import com.plzweightme.R
import com.plzweightme.app
import com.plzweightme.core.Entry
import com.plzweightme.core.Kg
import com.plzweightme.core.text
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Logs a weight, or changes [old]. Starts from the [last] weight, which is usually close. */
class EntryDialog(
    private val activity: Activity,
    private val old: Entry?,
    last: Entry?,
    private val done: () -> Unit,
) {
    private var at = old?.at ?: LocalDateTime.now()

    private val view = activity.layoutInflater.inflate(R.layout.entry_dialog, null)
    private val weight = view.findViewById<EditText>(R.id.weight)
    private val date = view.findViewById<Button>(R.id.date)
    private val time = view.findViewById<Button>(R.id.time)

    init {
        weight.weightInput()
        (old ?: last)?.let { weight.setText(Kg.number(it.grams)) }
        weight.selectAll()
        date.setOnClickListener { pickDate() }
        time.setOnClickListener { pickTime() }
        showTime()
    }

    fun show() {
        val builder = AlertDialog.Builder(activity)
            .setTitle(if (old == null) R.string.add else R.string.edit)
            .setView(view)
            .setPositiveButton(R.string.save, null)
            .setNegativeButton(R.string.cancel, null)
        if (old != null) builder.setNeutralButton(R.string.delete) { _, _ -> confirmDelete(old) }
        val box = builder.create()
        box.showTyping(weight) {
            val grams = Kg.parse(weight.text.toString())
            when {
                grams == null -> weight.error = activity.getString(R.string.weight_invalid)
                at > LocalDateTime.now() -> weight.error = activity.getString(R.string.time_future)
                else -> {
                    activity.app.store.save(Entry(old?.id ?: 0, at, grams))
                    box.dismiss()
                    done()
                }
            }
        }
    }

    private fun showTime() {
        date.text = at.toLocalDate().text()
        time.text = activity.clock(at.toLocalTime())
    }

    private fun pickDate() {
        val picker = DatePickerDialog(
            activity,
            { _, year, month, day ->
                at = LocalDate.of(year, month + 1, day).atTime(at.toLocalTime())
                showTime()
            },
            at.year, at.monthValue - 1, at.dayOfMonth,
        )
        picker.datePicker.maxDate = System.currentTimeMillis()
        picker.show()
    }

    private fun pickTime() = TimePickerDialog(
        activity,
        { _, hour, minute ->
            at = at.toLocalDate().atTime(LocalTime.of(hour, minute))
            showTime()
        },
        at.hour, at.minute, DateFormat.is24HourFormat(activity),
    ).show()

    private fun confirmDelete(entry: Entry) {
        AlertDialog.Builder(activity)
            .setTitle(R.string.delete_ask)
            .setMessage("${Kg.text(entry.grams)}, ${entry.at.toLocalDate().text()}")
            .setPositiveButton(R.string.delete) { _, _ ->
                activity.deleteWeights(listOf(entry))
                done()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }
}
