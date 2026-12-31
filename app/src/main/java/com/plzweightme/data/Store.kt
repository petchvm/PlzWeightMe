package com.plzweightme.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.plzweightme.core.Entry
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/**
 * All logged weights. Times are saved as the clock showed them, like 2026-12-31T09:40, so a trip to
 * another time zone doesn't move old weights to another day.
 */
class Store(context: Context) : SQLiteOpenHelper(context, "weights.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE weights (id INTEGER PRIMARY KEY, at TEXT NOT NULL, grams INTEGER NOT NULL)")
        db.execSQL("CREATE INDEX weights_at ON weights (at)")
    }

    override fun onUpgrade(db: SQLiteDatabase, old: Int, new: Int) = Unit

    /** Newest first. */
    fun all(): List<Entry> = readableDatabase
        .rawQuery("SELECT id, at, grams FROM weights ORDER BY at DESC, id DESC", null)
        .use { row ->
            buildList {
                while (row.moveToNext()) {
                    add(Entry(row.getLong(0), LocalDateTime.parse(row.getString(1)), row.getInt(2)))
                }
            }
        }

    fun hasAny(date: LocalDate): Boolean = readableDatabase
        .rawQuery("SELECT 1 FROM weights WHERE at LIKE ? LIMIT 1", arrayOf("$date%"))
        .use { it.moveToNext() }

    /** Adds the entry, or changes it if it was saved before. */
    fun save(entry: Entry) {
        if (entry.id == 0L) {
            writableDatabase.insertOrThrow("weights", null, values(entry))
        } else {
            writableDatabase.update("weights", values(entry), "id = ?", arrayOf("${entry.id}"))
        }
    }

    fun delete(id: Long) {
        writableDatabase.delete("weights", "id = ?", arrayOf("$id"))
    }

    /** Skips entries whose minute is already taken, so importing twice is harmless. */
    fun addNew(entries: List<Entry>): Int {
        val db = writableDatabase
        var added = 0
        db.beginTransaction()
        try {
            val taken = all().mapTo(HashSet()) { it.at }
            for (entry in entries) {
                if (!taken.add(entry.at)) continue
                db.insertOrThrow("weights", null, values(entry))
                added++
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return added
    }

    private fun values(entry: Entry) = ContentValues().apply {
        put("at", entry.at.truncatedTo(ChronoUnit.MINUTES).toString())
        put("grams", entry.grams)
    }
}
