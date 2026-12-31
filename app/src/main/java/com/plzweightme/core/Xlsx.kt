package com.plzweightme.core

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.StringReader
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.helpers.DefaultHandler

/** Excel files, which are a few XML files in a zip. */
object Xlsx {
    /** Far more than a lifetime of weights. Protects against files made to fill up the memory. */
    private const val MOST_BYTES = 48L * 1024 * 1024

    private const val TEXTS = "xl/sharedStrings.xml"
    private const val BOOK = "xl/workbook.xml"
    private val SHEET = Regex("""xl/worksheets/[^/]+\.xml""")
    private val COUNTS_FROM_1904 = Regex("""date1904="(1|true)"""")

    fun isZip(bytes: ByteArray) = bytes.size > 3 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()

    /** Every sheet, or nothing if this is another kind of zip. */
    fun read(bytes: ByteArray): List<Table> {
        val parts = unzip(bytes)
        val texts = parts[TEXTS]?.let { Texts().apply { read(it) }.all }.orEmpty()
        val old = parts[BOOK]?.let { COUNTS_FROM_1904.containsMatchIn(String(it)) } == true
        val dayZero = if (old) LocalDate.of(1904, 1, 1) else LocalDate.of(1899, 12, 30)
        return parts.filterKeys { SHEET.matches(it) }
            .toSortedMap(compareBy({ it.length }, { it }))
            .values.map { Table(Sheet(texts).apply { read(it) }.rows, dayZero) }
    }

    private fun unzip(bytes: ByteArray): Map<String, ByteArray> {
        val parts = HashMap<String, ByteArray>()
        var room = MOST_BYTES
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val name = (zip.nextEntry ?: break).name
                if (name != TEXTS && name != BOOK && !SHEET.matches(name)) continue
                val part = ByteArrayOutputStream()
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val count = zip.read(buffer)
                    if (count < 0) break
                    room -= count
                    if (room < 0) throw IOException("Too big")
                    part.write(buffer, 0, count)
                }
                parts[name] = part.toByteArray()
            }
        }
        return parts
    }

    private abstract class Part : DefaultHandler() {
        protected val text = StringBuilder()

        fun read(xml: ByteArray) = SAXParserFactory.newInstance()
            .apply { isNamespaceAware = true }
            .newSAXParser()
            .parse(ByteArrayInputStream(xml), this)

        override fun characters(letters: CharArray, start: Int, length: Int) {
            text.append(letters, start, length)
        }

        /** Nothing outside the file is ever loaded. */
        override fun resolveEntity(publicId: String?, systemId: String?) = InputSource(StringReader(""))
    }

    /** Excel keeps each text once, and cells point to it by number. */
    private class Texts : Part() {
        val all = ArrayList<String>()
        private val whole = StringBuilder()
        private var isHint = false

        override fun startElement(uri: String, name: String, full: String, values: Attributes) {
            when (name) {
                "si" -> whole.clear()
                // How to pronounce Japanese text.
                "rPh" -> isHint = true
                "t" -> text.clear()
            }
        }

        override fun endElement(uri: String, name: String, full: String) {
            when (name) {
                "si" -> all.add(whole.toString())
                "rPh" -> isHint = false
                "t" -> if (!isHint) whole.append(text)
            }
        }
    }

    private class Sheet(private val texts: List<String>) : Part() {
        val rows = ArrayList<List<String>>()
        private var row = ArrayList<String>()
        private var column = 0
        private var type: String? = null

        override fun startElement(uri: String, name: String, full: String, values: Attributes) {
            when (name) {
                "row" -> row = ArrayList()
                "c" -> {
                    // Empty cells are left out, so the name of the cell tells where it is.
                    column = values.getValue("r")?.let { column(it) } ?: row.size
                    type = values.getValue("t")
                    text.clear()
                }
                "v", "t" -> text.clear()
            }
        }

        override fun endElement(uri: String, name: String, full: String) {
            when (name) {
                "v" -> put(value(text.toString().trim()))
                "t" -> put(row.getOrNull(column).orEmpty() + text)
                "row" -> if (row.any { it.isNotBlank() }) rows.add(row)
            }
        }

        private fun value(text: String): String = when (type) {
            "s" -> texts.getOrNull(text.toIntOrNull() ?: -1).orEmpty()
            "str", "d" -> text
            "b", "e" -> ""
            // Also writes out numbers like 4.6387E4.
            else -> text.toBigDecimalOrNull()?.toPlainString() ?: text
        }

        private fun put(value: String) {
            if (column >= MOST_COLUMNS) return
            while (row.size <= column) row.add("")
            row[column] = value
        }

        /** 0 for A1, and 27 for AB1. */
        private fun column(cell: String) =
            cell.takeWhile { it in 'A'..'Z' }.take(3).fold(0) { sum, letter -> sum * 26 + (letter - 'A' + 1) } - 1
    }

    private const val MOST_COLUMNS = 200

    /** Oldest first, with real dates and numbers, so Excel can sort and chart them. */
    fun write(entries: List<Entry>): ByteArray {
        val rows = entries.sortedBy { it.at }.mapIndexed { i, entry ->
            val row = i + 2
            val day = entry.at.toLocalDate().toEpochDay() - LocalDate.of(1899, 12, 30).toEpochDay()
            val minutes = entry.at.hour * 60 + entry.at.minute
            val time = BigDecimal(minutes).divide(BigDecimal(24 * 60), 12, RoundingMode.HALF_UP).toPlainString()
            """<row r="$row"><c r="A$row" s="2"><v>$day</v></c><c r="B$row" s="3"><v>$time</v></c>""" +
                """<c r="C$row" s="4"><v>${Kg.number(entry.grams)}</v></c></row>"""
        }
        val names = listOf("Date", "Time", "Weight (kg)").mapIndexed { i, name ->
            """<c r="${'A' + i}1" s="1" t="inlineStr"><is><t>$name</t></is></c>"""
        }
        val sheet = """<worksheet xmlns="$MAIN"><sheetViews><sheetView workbookViewId="0">""" +
            """<pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>""" +
            """<cols><col min="1" max="3" width="13" customWidth="1"/></cols>""" +
            """<sheetData><row r="1">${names.joinToString("")}</row>${rows.joinToString("")}</sheetData></worksheet>"""

        val file = ByteArrayOutputStream()
        ZipOutputStream(file).use { zip ->
            for ((name, xml) in PARTS + ("xl/worksheets/sheet1.xml" to sheet)) {
                zip.putNextEntry(ZipEntry(name))
                zip.write("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>$xml""".toByteArray())
                zip.closeEntry()
            }
        }
        return file.toByteArray()
    }

    private const val MAIN = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
    private const val OFFICE = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
    private const val PACKAGE = "http://schemas.openxmlformats.org/package/2006"
    private const val TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml"

    /** Everything besides the weights. The styles are: plain, bold, date, time, and two decimals. */
    private val PARTS = listOf(
        "[Content_Types].xml" to """<Types xmlns="$PACKAGE/content-types">""" +
            """<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""" +
            """<Default Extension="xml" ContentType="application/xml"/>""" +
            """<Override PartName="/$BOOK" ContentType="$TYPE.sheet.main+xml"/>""" +
            """<Override PartName="/xl/styles.xml" ContentType="$TYPE.styles+xml"/>""" +
            """<Override PartName="/xl/worksheets/sheet1.xml" ContentType="$TYPE.worksheet+xml"/></Types>""",
        "_rels/.rels" to """<Relationships xmlns="$PACKAGE/relationships">""" +
            """<Relationship Id="rId1" Type="$OFFICE/officeDocument" Target="$BOOK"/></Relationships>""",
        BOOK to """<workbook xmlns="$MAIN" xmlns:r="$OFFICE"><sheets>""" +
            """<sheet name="Weights" sheetId="1" r:id="rId1"/></sheets></workbook>""",
        "xl/_rels/workbook.xml.rels" to """<Relationships xmlns="$PACKAGE/relationships">""" +
            """<Relationship Id="rId1" Type="$OFFICE/worksheet" Target="worksheets/sheet1.xml"/>""" +
            """<Relationship Id="rId2" Type="$OFFICE/styles" Target="styles.xml"/></Relationships>""",
        "xl/styles.xml" to """<styleSheet xmlns="$MAIN">""" +
            """<numFmts count="2"><numFmt numFmtId="164" formatCode="yyyy\-mm\-dd"/>""" +
            """<numFmt numFmtId="165" formatCode="hh:mm"/></numFmts>""" +
            """<fonts count="2"><font><sz val="11"/><name val="Calibri"/></font>""" +
            """<font><b/><sz val="11"/><name val="Calibri"/></font></fonts>""" +
            """<fills count="2"><fill><patternFill patternType="none"/></fill>""" +
            """<fill><patternFill patternType="gray125"/></fill></fills>""" +
            """<borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>""" +
            """<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>""" +
            """<cellXfs count="5"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>""" +
            """<xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/>""" +
            listOf(164, 165, 2).joinToString("") {
                """<xf numFmtId="$it" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>"""
            } + "</cellXfs></styleSheet>",
    )
}
