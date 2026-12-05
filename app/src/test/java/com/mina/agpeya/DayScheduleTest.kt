package com.mina.agpeya

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DayScheduleTest {
    private val prayers = listOf(
        "Prime" to "06:00",
        "Terce" to "09:00",
        "Sext" to "12:00",
        "Compline" to "21:00",
        "Midnight_1" to "00:00",
    )

    @Test
    fun currentIsLatestPrayerAtOrBeforeNow() {
        val schedule = daySchedule(prayers, nowMinutes = 10 * 60)
        assertEquals("Terce", schedule.currentKey)
        assertEquals("Sext", schedule.nextKey)
        assertEquals(120, schedule.minutesUntilNext)
        assertEquals(setOf("Prime"), schedule.passedKeys)
        assertEquals(1, schedule.currentIndex)
    }

    @Test
    fun midnightPrayerBelongsToTheEndOfThePrimeDay() {
        val schedule = daySchedule(prayers, nowMinutes = 23 * 60)
        assertEquals("Compline", schedule.currentKey)
        assertEquals("Midnight_1", schedule.nextKey)
        assertEquals(60, schedule.minutesUntilNext)
        assertEquals(setOf("Prime", "Terce", "Sext"), schedule.passedKeys)

        val afterMidnight = daySchedule(prayers, nowMinutes = 2 * 60)
        assertEquals("Midnight_1", afterMidnight.currentKey)
        assertEquals("Prime", afterMidnight.nextKey)
        assertEquals(240, afterMidnight.minutesUntilNext)
        assertEquals(prayers.size, afterMidnight.completedCount)
    }

    @Test
    fun dayRestartsAtPrime() {
        val schedule = daySchedule(prayers, nowMinutes = 6 * 60)
        assertEquals("Prime", schedule.currentKey)
        assertTrue(schedule.passedKeys.isEmpty())
        assertEquals(1, schedule.completedCount)
    }

    @Test
    fun beforeFirstPrayerKeepsYesterdaysLastPrayerCurrent() {
        val schedule = daySchedule(listOf("Prime" to "06:00", "Compline" to "21:00"), nowMinutes = 60)
        assertEquals("Compline", schedule.currentKey)
        assertEquals("Prime", schedule.nextKey)
        assertEquals(setOf("Prime"), schedule.passedKeys)
    }

    @Test
    fun invalidTimesAreRejectedByParser() {
        assertEquals(null, parseMinutes("25:00"))
        assertEquals(null, parseMinutes("bad"))
        assertEquals(90, parseMinutes("01:30"))
    }
}
