package com.plzweightme.core

import java.nio.charset.Charset
import java.time.LocalDate

/** Lines of cells. [dayZero] is what day 0 is for dates that are saved as a number, like in Excel. */
class Table(val rows: List<List<String>>, val dayZero: LocalDate = LocalDate.of(1899, 12, 30))

object Csv {
    val SEPARATORS = listOf(';', '\t', ',')

    fun decode(bytes: ByteArray): String {
        val marked = { a: Int, b: Int -> bytes.size > 1 && bytes[0] == a.toByte() && bytes[1] == b.toByte() }
        val letters: Charset = when {
            marked(0xFF, 0xFE) -> Charsets.UTF_16LE
            marked(0xFE, 0xFF) -> Charsets.UTF_16BE
            else -> Charsets.UTF_8
        }
        return String(bytes, letters).removePrefix("\uFEFF")
    }

    /** Leaves out empty lines. Cells in quotes can hold the separator and line breaks. */
    fun read(text: String, separator: Char): List<List<String>> {
        val rows = ArrayList<List<String>>()
        var row = ArrayList<String>()
        val cell = StringBuilder()
        var quoted = false

        fun endCell() {
            row.add(cell.toString().trim())
            cell.clear()
        }

        fun endRow() {
            endCell()
            if (row.any { it.isNotEmpty() }) rows.add(row)
            row = ArrayList()
        }

        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                quoted && c == '"' && text.getOrNull(i + 1) == '"' -> {
                    cell.append(c)
                    i++
                }
                quoted && c == '"' -> quoted = false
                quoted -> cell.append(c)
                c == '"' && cell.isBlank() -> {
                    cell.clear()
                    quoted = true
                }
                c == separator -> endCell()
                c == '\n' || c == '\r' -> endRow()
                else -> cell.append(c)
            }
            i++
        }
        endRow()
        return rows
    }

    /** Oldest first, in a form that every spreadsheet understands and [WeightFile] reads back. */
    fun write(entries: List<Entry>): String = buildString {
        append("Date,Time,Weight (kg)\r\n")
        for (entry in entries.sortedBy { it.at }) {
            append("${entry.at.toLocalDate()},${entry.at.toLocalTime()},${Kg.number(entry.grams)}\r\n")
        }
    }
}
