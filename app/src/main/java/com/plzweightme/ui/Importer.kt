package com.plzweightme.ui

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.plzweightme.R
import com.plzweightme.app
import com.plzweightme.core.Entry
import com.plzweightme.core.Kg
import com.plzweightme.core.Mass
import com.plzweightme.core.WeightFile
import com.plzweightme.core.text
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale

/** Brings in weights from files. Shows what it found before saving anything. */
class Importer(private val activity: Activity, private val done: () -> Unit) {

    fun pick() {
        // Phones disagree on what type a CSV file is, so this shows every file.
        val picker = Intent(Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("*/*")
            .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
        try {
            @Suppress("DEPRECATION")
            activity.startActivityForResult(picker, REQUEST)
        } catch (e: ActivityNotFoundException) {
            say(activity.getString(R.string.import_no_picker))
        }
    }

    fun onResult(request: Int, result: Int, data: Intent?) {
        if (request != REQUEST || result != Activity.RESULT_OK || data == null) return
        val many = data.clipData
        val files = if (many == null) listOfNotNull(data.data) else List(many.itemCount) { many.getItemAt(it).uri }
        // Reading from cloud storage can take a while.
        Thread {
            val found = files.map { read(it) }
            activity.runOnUiThread {
                if (!activity.isDestroyed) confirm(WeightFile.join(found.filterNotNull()), found.count { it == null })
            }
        }.start()
    }

    /** Null if there are no weights in it. */
    private fun read(file: Uri): WeightFile? = try {
        activity.contentResolver.openInputStream(file)?.use { input ->
            val bytes = ByteArrayOutputStream()
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                bytes.write(buffer, 0, count)
                if (bytes.size() > MOST_BYTES) throw IOException("Too big")
            }
            WeightFile.read(bytes.toByteArray(), Locale.getDefault(), ZoneId.systemDefault(), LocalDateTime.now())
        }?.takeIf { file -> Mass.entries.any { file.entries(it).entries.isNotEmpty() } }
    } catch (e: Exception) {
        // A file provider from another app can throw anything, and so can a broken Excel file.
        null
    }

    private fun confirm(file: WeightFile, useless: Int) {
        val other = if (file.guess == Mass.KG) Mass.LB else Mass.KG
        when {
            file.entries(file.guess).entries.isNotEmpty() -> confirm(file, file.guess, useless)
            file.entries(other).entries.isNotEmpty() -> confirm(file, other, useless)
            else -> say(activity.getString(R.string.import_nothing))
        }
    }

    private fun confirm(file: WeightFile, unit: Mass, useless: Int) {
        val found = file.entries(unit)
        val entries = found.entries
        val res = activity.resources
        val text = mutableListOf(
            res.getQuantityString(
                R.plurals.import_found, entries.size, entries.size,
                entries.minOf { it.at }.toLocalDate().text(), entries.maxOf { it.at }.toLocalDate().text(),
                Kg.text(entries.minOf { it.grams }), Kg.text(entries.maxOf { it.grams }),
            ),
        )
        if (found.unread > 0) {
            text += res.getQuantityString(R.plurals.import_unread, found.unread, found.unread)
        }
        if (useless > 0) text += res.getQuantityString(R.plurals.import_useless, useless, useless)

        val box = AlertDialog.Builder(activity)
            .setTitle(R.string.import_title)
            .setPositiveButton(R.string.import_yes) { _, _ -> save(entries) }
            .setNegativeButton(R.string.cancel, null)
        val other = if (unit == Mass.KG) Mass.LB else Mass.KG
        if (file.unsure) {
            text += activity.getString(if (unit == Mass.KG) R.string.import_as_kg else R.string.import_as_lb)
            if (file.entries(other).entries.isNotEmpty()) {
                box.setNeutralButton(if (unit == Mass.KG) R.string.import_use_lb else R.string.import_use_kg) { _, _ ->
                    confirm(file, other, useless)
                }
            }
        }
        box.setMessage(text.joinToString("\n\n")).show()
    }

    private fun save(entries: List<Entry>) {
        val added = activity.app.store.addNew(entries)
        val known = entries.size - added
        var text = activity.resources.getQuantityString(R.plurals.import_done, added, added)
        if (known > 0) text += " " + activity.getString(R.string.import_known, known)
        say(text)
        done()
    }

    private fun say(text: String) = Toast.makeText(activity, text, Toast.LENGTH_LONG).show()

    private companion object {
        const val REQUEST = 1
        const val MOST_BYTES = 20 * 1024 * 1024
    }
}
