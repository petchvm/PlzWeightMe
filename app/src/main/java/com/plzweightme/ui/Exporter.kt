package com.plzweightme.ui

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.plzweightme.R
import com.plzweightme.app
import com.plzweightme.core.Csv
import com.plzweightme.core.Entry
import com.plzweightme.core.Xlsx
import java.time.LocalDate

/** Saves every weight to a file, in a place the user picks. */
class Exporter(private val activity: Activity) {

    private enum class Format(val label: Int, val ending: String, val type: String) {
        CSV(R.string.export_csv, "csv", "text/csv"),
        EXCEL(
            R.string.export_excel, "xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        );

        fun write(entries: List<Entry>) = when (this) {
            CSV -> Csv.write(entries).toByteArray()
            EXCEL -> Xlsx.write(entries)
        }
    }

    fun ask() {
        if (activity.app.store.all().isEmpty()) {
            say(activity.getString(R.string.export_nothing))
            return
        }
        AlertDialog.Builder(activity)
            .setTitle(R.string.export_title)
            .setItems(Format.entries.map { activity.getString(it.label) }.toTypedArray()) { _, i ->
                pickPlace(Format.entries[i])
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun pickPlace(format: Format) {
        val picker = Intent(Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType(format.type)
            .putExtra(Intent.EXTRA_TITLE, "PlzWeightMe ${LocalDate.now()}.${format.ending}")
        try {
            // The answer may come to a new screen, so its number says which format it was.
            @Suppress("DEPRECATION")
            activity.startActivityForResult(picker, REQUEST + format.ordinal)
        } catch (e: ActivityNotFoundException) {
            say(activity.getString(R.string.import_no_picker))
        }
    }

    fun onResult(request: Int, result: Int, data: Intent?) {
        val format = Format.entries.getOrNull(request - REQUEST) ?: return
        val place = data?.data
        if (result != Activity.RESULT_OK || place == null) return
        Thread {
            val entries = activity.app.store.all()
            val saved = save(place, format.write(entries))
            val text = if (saved) {
                activity.resources.getQuantityString(R.plurals.export_done, entries.size, entries.size)
            } else {
                activity.getString(R.string.export_failed)
            }
            activity.runOnUiThread { say(text) }
        }.start()
    }

    private fun save(place: Uri, bytes: ByteArray): Boolean = try {
        // "t" empties the file first, when an existing one was picked.
        val file = activity.contentResolver.openOutputStream(place, "wt")
        file?.use { it.write(bytes) }
        file != null
    } catch (e: Exception) {
        // A file provider from another app can throw anything.
        false
    }

    private fun say(text: String) = Toast.makeText(activity, text, Toast.LENGTH_LONG).show()

    private companion object {
        const val REQUEST = 10
    }
}
