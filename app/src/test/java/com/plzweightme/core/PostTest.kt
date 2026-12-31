package com.plzweightme.core

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PostTest {
    private val end = LocalDate.of(2027, 1, 2)
    private val goal = Goal(90_000, 80_000)

    /** One weight for each day, the last one on [end]. */
    private fun entries(vararg grams: Int) = grams.mapIndexed { i, weight ->
        Entry(i.toLong(), end.minusDays(grams.size - 1L - i).atTime(7, 0), weight)
    }

    private val twoWeeks = entries(*IntArray(7) { 86_000 }, *IntArray(6) { 85_400 }, 85_050)

    @Test
    fun `says how the week went`() {
        val post = Post.of(twoWeeks, goal, end)!!
        assertEquals("85.05", post.weight)
        assertEquals("Sat 2 Jan 2027", post.date)
        assertEquals("-0.65 kg", post.change)
        assertEquals("5.05 kg", post.left)
        assertEquals(true, post.good)
        assertEquals("New lowest weight!", post.milestone)
        assertEquals(Mood.PROUD.face, post.face)
        assertEquals(
            """{"allowed_mentions":{"parse":[]},"attachments":[{"id":0,"filename":"weight.png",""" +
                """"description":"85.05 kg on Sat 2 Jan 2027. -0.65 kg weekly average. 5.05 kg to go. New lowest weight!"}]}""",
            post.json,
        )
    }

    @Test
    fun `cheers when the week went the wrong way`() {
        val post = Post.of(twoWeeks, Goal(80_000, 90_000), end)!!
        assertEquals(false, post.good)
        assertEquals(Mood.BRAVE.face, post.face)
    }

    @Test
    fun `leaves out what it doesn't know`() {
        val post = Post.of(entries(85_000), null, end)!!
        assertNull(post.change)
        assertNull(post.left)
        assertNull(post.good)
        assertFalse(post.reached)
        assertNull(post.milestone)
        assertEquals("85.0 kg on Sat 2 Jan 2027", post.words)
        assertNull(Post.of(entries(85_000), goal, end.plusDays(7)))
    }

    @Test
    fun `celebrates the goal`() {
        val post = Post.of(twoWeeks, Goal(90_000, 86_000), end)!!
        assertTrue(post.showsReached)
        assertNull(post.left)
        assertNull(post.good)
        assertEquals(Mood.PROUD.face, post.face)
        assertTrue(post.words, post.words.endsWith("average. Goal reached!"))

        // The first time gets a banner, and says it only once.
        val first = Post.of(twoWeeks, Goal(90_000, 85_500), end)!!
        assertEquals(Milestone.GOAL, first.milestone)
        assertFalse(first.showsReached)
        assertTrue(first.words, first.words.endsWith("average. Goal reached!"))
    }

    @Test
    fun `says so when the weight is from an earlier day`() {
        val post = Post.of(twoWeeks, goal, end.plusDays(1))!!
        assertEquals("Sun 3 Jan 2027 (weighed 2 Jan)", post.date)
    }

    @Test
    fun `charts up to 30 days, and nothing after the post`() {
        val long = Post.of(entries(*IntArray(40) { 85_000 + it }), goal, end)!!
        assertEquals(30, long.chart.size)
        assertEquals("last 30 days", long.chartName)
        assertEquals(end.minusDays(29), long.chartStart)
        val short = Post.of(twoWeeks, goal, end)!!
        assertEquals("last 14 days", short.chartName)
        val late = Post.of(twoWeeks, goal, end.minusDays(3))!!
        assertEquals(end.minusDays(3), late.chart.last().date)
        assertEquals("85.4", late.weight)
    }
}
