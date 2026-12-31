package com.plzweightme.core

import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WeightFileTest {
    private val now = LocalDateTime.of(2026, 12, 31, 20, 0)
    private val zone = ZoneId.of("Asia/Manila")

    private fun read(bytes: ByteArray, phone: Locale = Locale.US) = WeightFile.read(bytes, phone, zone, now)

    private fun read(text: String, phone: Locale = Locale.US) = read(text.toByteArray(), phone)

    /** Like "2026-12-31T19:05 85.5". */
    private fun WeightFile.list(unit: Mass = guess) = entries(unit).entries.map { "${it.at} ${Kg.number(it.grams)}" }

    private fun check(text: String, vararg wanted: String, unsure: Boolean = false, unread: Int = 0, phone: Locale = Locale.US) {
        val file = read(text, phone)
        assertEquals(text, wanted.toList(), file.list())
        assertEquals(text, unsure, file.unsure)
        assertEquals(text, unread, file.entries().unread)
    }

    @Test
    fun `reads WeightLogger, with its commas in the date`() {
        val names = "Recorded At,Weight,Body Fat,Body Water,Muscle Mass,Daily Calorie Intake," +
            "Physique Rating,Visceral Fat Rating,Bone Mass,Metabolic Age\n"
        val rest = ",85.5,null,null,null,null,null,null,null,null\n"
        for (date in listOf(
            "December 31, 2026 19:05",
            "December 31, 2026 7:05 PM",
            "December 31, 2026 7:05\u202FPM",
            "31 December 2026 19:05",
            "31 December 2026 7:05 pm",
        )) {
            check(names + date + rest, "2026-12-31T19:05 85.5", unsure = true)
        }
        check("${names}31. Dezember 2026 19:05$rest", "2026-12-31T19:05 85.5", unsure = true, phone = Locale.GERMANY)
        check("${names}31 décembre 2026 19:05$rest", "2026-12-31T19:05 85.5", unsure = true, phone = Locale.FRANCE)
        check(
            "${names}December 1, 2026 06:06,86.5,20.1,55.0,50.2,2000,5,3,2.9,30\n",
            "2026-12-01T06:06 86.5", unsure = true,
        )
    }

    @Test
    fun `reads Libra`() {
        check(
            "#date;weight;weight trend;body fat;body fat trend;comment\n" +
                "2015-11-02 08:25:00;91.1;91.0;;;\n2015-11-03 08:32:00;90.9;91.0;;;hi, there\n",
            "2015-11-02T08:25 91.1", "2015-11-03T08:32 90.9", unsure = true,
        )
        check(
            "#Version:6\n#Units:lbs\n\n#date;weight;weight trend\n2015-11-02T00:25:00.000Z;200;200\n",
            "2015-11-02T08:25 90.72",
        )
    }

    @Test
    fun `reads openScale, old and new`() {
        check(
            "biceps,bone,comment,dateTime,fat,weight\n0.0,0.0,,2025-04-07 08:30,18.2,88.5\n",
            "2025-04-07T08:30 88.5", unsure = true,
        )
        check(
            "DATE,TIME,SOURCE,BODY_FAT,WEIGHT\n2025-04-07,08:30:12.345,manual,,88.5\n2025-04-08,08:31,manual,18,\n",
            "2025-04-07T08:30 88.5", unsure = true,
        )
    }

    @Test
    fun `reads Samsung Health, which keeps UTC and the time zone apart`() {
        val p = "com.samsung.health.weight"
        check(
            "$p,6302001,4\n$p.create_sh_ver,$p.start_time,$p.time_offset,$p.weight,$p.height,$p.create_time\n" +
                "1.0,2024-03-04 23:30:00.000,UTC+0530,88.4,178,2024-03-05 05:00:00.000\n" +
                "1.0,2024-03-10 02:15:00.000,UTC-0300,88.1,178,2024-03-10 07:45:00.000\n" +
                "1.0,2024-03-12 03:00:00.000,UTC+0530,,178,2024-03-12 08:30:00.000\n",
            "2024-03-05T05:00 88.4", "2024-03-09T23:15 88.1",
        )
        check(
            "$p,6302001,4\ncreate_time,start_time,weight,time_offset\n" +
                "2024-03-04 23:31:00.000,2024-03-04 23:30:00.000,88.4,UTC+0530\n",
            "2024-03-04T23:30 88.4", unsure = true,
        )
    }

    @Test
    fun `reads Withings, Renpho, Zepp, Google Fit and Health Connect`() {
        check(
            "\"Date\",\"Weight (kg)\",\"Fat mass (kg)\",\"Comments\"\n" +
                "\"2024-03-05 07:41:12\",\"88.4\",\"13.2\",\"\"\n\"2024-03-12 07:35:40\",\"88.1\",\"\",\"after, \"\"run\"\"\"\n",
            "2024-03-05T07:41 88.4", "2024-03-12T07:35 88.1",
        )
        check(
            "\"Time of Measurement\",\"Weight(lb)\",\"BMI\",\"Fat-Free Body Weight(lb)\"\n\"2024-03-05 07:41:12\",\"195.2\",\"22.8\",\"130\"\n",
            "2024-03-05T07:41 88.54",
        )
        check("time,weight,height\n2024-03-05 12:00:00+0000,88.4,178\n", "2024-03-05T20:00 88.4", unsure = true)
        check("timestamp,weight,height\n1709640000,88.4,178\n", "2024-03-05T20:00 88.4", unsure = true)
        check(
            "Date,Move Minutes count,Calories (kcal),Average weight (kg),Max weight (kg)\n" +
                "2024-03-04,45,2100,,\n2024-03-05,50,2200,88.4,88.6\n",
            "2024-03-05T00:00 88.4",
        )
        check(
            "Time,Weight (kg)\n2024-03-05T12:00:00Z,88.4\n2024-03-12T17:30:00+05:30,88.1\n",
            "2024-03-05T20:00 88.4", "2024-03-12T17:30 88.1",
        )
    }

    @Test
    fun `reads Fitbit, whose files can be in pounds`() {
        val json = """[{
            "logId" : 1709640000000, "weight" : 194.6, "bmi" : 22.8,
            "date" : "03/05/24", "time" : "07:41:12", "source" : "API"
          },{ "logId" : 1710244800000, "weight" : 195, "date" : "03/12/24", "time" : "07:35:40" }]"""
        check(json, "2024-03-05T07:41 88.27", "2024-03-12T07:35 88.45", unsure = true, phone = Locale.GERMANY)
        assertEquals("2024-03-05T07:41 194.6", read(json).list(Mass.KG)[0])
        check(
            "Body\nDate,Weight,BMI,Fat\n2024-03-05,88.4,22.8,18.2\n2024-03-12,88.1,22.7,18.1\n\n" +
                "Foods\nDate,Calories In\n2024-03-05,\"2,100\"\n",
            "2024-03-05T00:00 88.4", "2024-03-12T00:00 88.1", unsure = true,
        )
    }

    @Test
    fun `reads your own table, in any language or without names`() {
        check("date,weight\n2024-03-05,88.4 kg\n2024-03-06,195 lbs\n", "2024-03-05T00:00 88.4", "2024-03-06T00:00 88.45")
        check("Day\tWeight\n5 Mar 2024\t88,4\n", "2024-03-05T00:00 88.4", unsure = true)
        check("Date,Weight,Unit\n2024-03-05,195,lb\n2024-03-06,88,kg\n", "2024-03-05T00:00 88.45", "2024-03-06T00:00 88.0")
        check("2024-03-05,88.4\n2024-03-06,88.2\n", "2024-03-05T00:00 88.4", "2024-03-06T00:00 88.2", unsure = true)
        check(
            "\"Datum\";\"Gewicht (kg)\";\"Fettmasse (kg)\"\n\"05.03.2024 07:41\";\"88,4\";\"23,2\"\n",
            "2024-03-05T07:41 88.4",
        )
        check("Date;Poids (kg)\n05/03/2024;88,4\n", "2024-03-05T00:00 88.4", phone = Locale.FRANCE)
        val utf16 = byteArrayOf(-1, -2) + "Date\tWeight (kg)\r\n2024-03-05\t88.4\r\n".toByteArray(Charsets.UTF_16LE)
        assertEquals(listOf("2024-03-05T00:00 88.4"), read(utf16).list())
        assertEquals(listOf("2024-03-05T00:00 88.4"), read("\uFEFFDate,Weight\n2024-03-05,88.4").list())
    }

    @Test
    fun `finds out if the day or the month comes first`() {
        val names = "date,weight\n"
        check("${names}03/04/2024,88.4\n03/25/2024,88.4\n", "2024-03-04T00:00 88.4", "2024-03-25T00:00 88.4", unsure = true, phone = Locale.UK)
        check("${names}03/04/2024,88.4\n25/04/2024,88.4\n", "2024-04-03T00:00 88.4", "2024-04-25T00:00 88.4", unsure = true)
        check("${names}03/04/2024 7:05 PM,88.4\n", "2024-03-04T19:05 88.4", unsure = true)
        check("${names}03/04/2024 7:05 PM,88.4\n", "2024-04-03T19:05 88.4", unsure = true, phone = Locale.UK)
        check("${names}03.04.2024,88.4\n", "2024-04-03T00:00 88.4", unsure = true)
    }

    @Test
    fun `counts lines it can't read`() {
        check(
            "date,weight\n2024-03-05,88.4\nsomeday,88.4\n2024-02-30,88.4\n2024-03-06,0.0\n2024-03-07,heavy\n2027-01-20,88.4\n",
            "2024-03-05T00:00 88.4", unsure = true, unread = 5,
        )
    }

    @Test
    fun `finds nothing in other files`() {
        for (text in listOf(
            "", "\n\n", "a file\nof something else", "date,steps\n2024-03-05,72\n", "{}", "[1, 2]", "<html>hi</html>",
            "Datum;Bedrag\n2024-03-05;25,00\n2024-03-06;310,00\n2024-03-07;99,00\n",
        )) {
            assertTrue(text, read(text).entries().entries.isEmpty())
        }
        assertTrue(read(ByteArray(3000) { (it * 7).toByte() }).entries().entries.isEmpty())
        assertTrue(read(zip("photo.jpg" to "x")).entries().entries.isEmpty())
    }

    @Test
    fun `joins files, and asks about the unit if one doesn't say`() {
        val kilos = read("Date,Weight (kg)\n2024-03-05,88.4\n")
        val fitbit = read("""[{"weight": 194.6, "date": "03/06/24", "time": "07:41:12"}]""")
        val both = WeightFile.join(listOf(kilos, fitbit))
        assertTrue(both.unsure)
        assertEquals(listOf("2024-03-05T00:00 88.4", "2024-03-06T07:41 88.27"), both.list())
        assertFalse(WeightFile.join(listOf(kilos)).unsure)
        assertTrue(WeightFile.join(emptyList()).entries().entries.isEmpty())
    }

    @Test
    fun `reads back everything it exports`() {
        val start = LocalDate.of(2024, 1, 1).atStartOfDay()
        // Every minute of a day is in here, and weights with every ending.
        val entries = List(1440) { Entry(0, start.plusDays(it / 2L).plusMinutes(it.toLong()), 60_000 + it * 10) }
            .sortedBy { it.at }
        for (bytes in listOf(Csv.write(entries.reversed()).toByteArray(), Xlsx.write(entries.reversed()))) {
            val file = read(bytes, Locale.GERMANY)
            assertEquals(entries, file.entries().entries)
            assertFalse(file.unsure)
        }
        assertEquals("Date,Time,Weight (kg)\r\n2024-01-01,00:00,60.0\r\n", Csv.write(entries.take(1)))
    }

    @Test
    fun `reads Excel files from other programs`() {
        val sheet = """<x:worksheet xmlns:x="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><x:sheetData>
            <x:row r="2"><x:c r="B2" t="s"><x:v>0</x:v></x:c><x:c r="D2" t="s"><x:v>1</x:v></x:c></x:row>
            <x:row r="3"><x:c r="B3" s="1"><x:v>45356.320138888892</x:v></x:c><x:c r="D3"><x:v>88.400000000000006</x:v></x:c></x:row>
            <x:row r="4"><x:c r="B4" t="inlineStr"><x:is><x:t>6 Mar </x:t></x:is></x:c><x:c r="C4"/><x:c r="D4"><x:v>7.21E1</x:v></x:c></x:row>
            </x:sheetData></x:worksheet>"""
        val texts = """<sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><si><t>Date</t></si>
            <si><r><t>Weight </t></r><r><t>(kg)</t></r><rPh sb="0" eb="1"><t>x</t></rPh></si></sst>"""
        val file = read(
            zip(
                "xl/worksheets/sheet2.xml" to sheet, "xl/sharedStrings.xml" to texts,
                "xl/worksheets/sheet1.xml" to "<worksheet><sheetData/></worksheet>",
            ),
        )
        assertEquals(listOf("2024-03-05T07:41 88.4"), file.list())
        assertEquals(1, file.entries().unread)
        assertFalse(file.unsure)

        val old = """<worksheet><sheetData><row><c t="str"><v>date</v></c><c t="str"><v>weight</v></c></row>
            <row><c><v>43894</v></c><c><v>88.4</v></c></row></sheetData></worksheet>"""
        val book = """<workbook><workbookPr date1904="1"/></workbook>"""
        assertEquals(
            listOf("2024-03-05T00:00 88.4"),
            read(zip("xl/workbook.xml" to book, "xl/worksheets/sheet1.xml" to old)).list(),
        )
    }

    private fun zip(vararg parts: Pair<String, String>): ByteArray {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { zip ->
            for ((name, text) in parts) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(text.toByteArray())
            }
        }
        return bytes.toByteArray()
    }
}
