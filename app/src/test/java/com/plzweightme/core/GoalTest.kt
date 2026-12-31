package com.plzweightme.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GoalTest {
    private val lose = Goal(90_000, 80_000)
    private val gain = Goal(50_000, 60_000)

    @Test
    fun `shows progress towards a lower weight`() {
        assertEquals(0, lose.percent(91_000))
        assertEquals(0, lose.percent(90_000))
        assertEquals(10, lose.percent(89_000))
        assertEquals(29, lose.percent(87_050))
        assertEquals(99, lose.percent(80_010))
        assertEquals(100, lose.percent(80_000))
        assertEquals(100, lose.percent(79_000))
    }

    @Test
    fun `says how much is left`() {
        assertEquals(10_000, lose.left(90_000))
        assertEquals(0, lose.left(79_000))
    }

    @Test
    fun `works for gaining too`() {
        assertEquals(50, gain.percent(55_000))
        assertEquals(0, gain.percent(49_000))
        assertEquals(5_000, gain.left(55_000))
        assertEquals(100, gain.percent(61_000))
    }

    @Test
    fun `knows which way is away`() {
        assertTrue(lose.isAway(10.0))
        assertFalse(lose.isAway(-10.0))
        assertFalse(lose.isAway(4.0))
        assertTrue(gain.isAway(-10.0))
        assertFalse(gain.isAway(10.0))
    }

    @Test
    fun `keeps up with a goal equal to the start`() {
        val stay = Goal(80_000, 80_000)
        assertEquals(100, stay.percent(80_000))
        assertEquals(0, stay.percent(80_100))
    }
}
