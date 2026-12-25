package com.mina.agpeya

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FlakeSeatsTest {
    @Test
    fun everyCountOfHoursStandsEvenlyOnTheSnowflake() {
        for (hours in 1..12) {
            val arms = flakeArms(hours)
            val seats = flakeSeats(hours)
            assertEquals("arms of $hours", 0, arms % 2)
            assertEquals("seats of $hours", hours, seats.distinct().size)
            assertTrue("clockwise for $hours", seats == seats.sorted() && seats.all { it in 0 until arms })
            assertEquals("mirrored for $hours", seats.toSet(), seats.map { (arms - it) % arms }.toSet())
        }
    }
}
