package com.plzweightme.ui

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.plzweightme.R
import com.plzweightme.app
import com.plzweightme.core.Kg
import com.plzweightme.core.WeightLoggerCsv
import com.plzweightme.core.text
import java.util.Locale

/** Brings in the history from WeightLogger. Shows what it found before saving anything. */
class Importer(private val activity: Activity, private val done: () -> Unit) {

    fun pick() {
        // Phones disagree on what type a CSV file is, so this shows every file.
        val picker = Intent(Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("*/*")
        try {
            @Suppress("DEPRECATION")
            activity.startActivityForResult(picker, REQUEST)
        } catch (e: ActivityNotFoundException) {
            say(activity.getString(R.string.import_no_picker))
        }
    }

    fun onResult(request: Int, result: Int, data: Intent?) {
        val file = data?.data
        if (request != REQUEST || result != Activity.RESULT_OK || file == null) return
        // Reading from cloud storage can take a while.
        Thread {
            val found = read(file)
            activity.runOnUiThread { if (!activity.isDestroyed) confirm(found) }
        }.start()
    }

    private fun read(file: Uri): WeightLoggerCsv.Result? = try {
        activity.contentResolver.openInputStream(file)?.use {
            WeightLoggerCsv.read(it.reader().readText(), Locale.getDefault())
        }
    } catch (e: Exception) {
        // A file provider from another app can throw anything.
        null
    }

    private fun confirm(found: WeightLoggerCsv.Result?) {
        if (found == null || found.entries.isEmpty()) {
            say(activity.getString(R.string.import_nothing))
            return
        }
        val entries = found.entries
        val res = activity.resources
        var text = res.getQuantityString(
            R.plurals.import_found, entries.size, entries.size,
            entries.minOf { it.at }.toLocalDate().text(), entries.maxOf { it.at }.toLocalDate().text(),
            Kg.text(entries.minOf { it.grams }), Kg.text(entries.maxOf { it.grams }),
        )
        if (found.unread > 0) {
            text += "\n\n" + res.getQuantityString(R.plurals.import_unread, found.unread, found.unread)
        }
        AlertDialog.Builder(activity)
            .setTitle(R.string.import_title)
            .setMessage(text)
            .setPositiveButton(R.string.import_yes) { _, _ -> save(found) }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun save(found: WeightLoggerCsv.Result) {
        val added = activity.app.store.addNew(found.entries)
        val known = found.entries.size - added
        var text = activity.resources.getQuantityString(R.plurals.import_done, added, added)
        if (known > 0) text += " " + activity.getString(R.string.import_known, known)
        say(text)
        done()
    }

    private fun say(text: String) = Toast.makeText(activity, text, Toast.LENGTH_LONG).show()

    private companion object {
        const val REQUEST = 1
    }
}
