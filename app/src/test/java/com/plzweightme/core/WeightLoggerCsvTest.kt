package com.plzweightme.core

import java.time.LocalDateTime
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class WeightLoggerCsvTest {
    private val header = "Recorded At,Weight,Body Fat,Body Water,Muscle Mass,Daily Calorie Intake," +
        "Physique Rating,Visceral Fat Rating,Bone Mass,Metabolic Age\n"
    private val rest = ",null,null,null,null,null,null,null,null\n"

    private fun read(vararg lines: String, phone: Locale = Locale.US) =
        WeightLoggerCsv.read(header + lines.joinToString("") { it + rest }, phone)

    @Test
    fun `reads every way English phones write dates`() {
        val evening = LocalDateTime.of(2026, 12, 31, 19, 5)
        for (date in listOf(
            "December 31, 2026 19:05",
            "December 31, 2026 7:05 PM",
            "December 31, 2026 7:05\u202FPM",
            "31 December 2026 19:05",
            "31 December 2026 7:05 pm",
        )) {
            val result = read("$date,85.5")
            assertEquals(date, listOf(Entry(0, evening, 85_500)), result.entries)
            assertEquals(date, 0, result.unread)
        }
    }

    @Test
    fun `reads the language of the phone`() {
        val result = read("31. Dezember 2026 19:05,85.5", phone = Locale.GERMANY)
        assertEquals(LocalDateTime.of(2026, 12, 31, 19, 5), result.entries.single().at)
    }

    @Test
    fun `takes the weight when other columns are filled in`() {
        val text = header + "December 1, 2026 06:06,86.5,20.1,55.0,50.2,2000,5,3,2.9,30\n"
        assertEquals(86_500, WeightLoggerCsv.read(text, Locale.US).entries.single().grams)
    }

    @Test
    fun `counts lines it can't read`() {
        val result = read("December 31, 2026 19:05,85.5", "someday,85.5", "December 30, 2026 19:05,0.0")
        assertEquals(1, result.entries.size)
        assertEquals(2, result.unread)
        assertEquals(1, WeightLoggerCsv.read("a file\nof something else", Locale.US).unread)
        assertEquals(0, WeightLoggerCsv.read("", Locale.US).entries.size)
    }
}
