package com.mina.agpeya.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class CopticCalendarTest {
    private fun day(y: Int, m: Int, d: Int) = CopticCalendar.day(CopticCalendar.gregorianToJdn(y, m, d), y)

    @Test
    fun christmasIs29Kiahk() {
        val christmas = day(2025, 1, 7)
        assertEquals(CopticDate(1741, 4, 29), christmas.coptic)
        assertEquals(CopticFeast.NATIVITY, christmas.feast)
        assertEquals(ChurchSeason.NATIVITY, christmas.season)
        assertEquals(0, christmas.daysToNativity)
    }

    @Test
    fun jdnRoundTrip() {
        assertEquals(20250107, CopticCalendar.jdnToDayKey(CopticCalendar.gregorianToJdn(2025, 1, 7)))
        assertEquals(20241231, CopticCalendar.jdnToDayKey(CopticCalendar.gregorianToJdn(2024, 12, 31)))
    }

    @Test
    fun newYearIsFirstThout() {
        assertEquals(CopticDate(1741, 1, 1), day(2024, 9, 11).coptic)
        assertEquals(CopticDate(1740, 1, 1), day(2023, 9, 12).coptic)
    }

    @Test
    fun easterDates() {
        assertEquals(CopticCalendar.gregorianToJdn(2024, 5, 5), CopticCalendar.easterJdn(2024))
        assertEquals(CopticCalendar.gregorianToJdn(2025, 4, 20), CopticCalendar.easterJdn(2025))
        assertEquals(CopticCalendar.gregorianToJdn(2026, 4, 12), CopticCalendar.easterJdn(2026))
    }

    @Test
    fun seasons() {
        val kiahk = day(2026, 12, 10)
        assertEquals(CopticDate(1743, 4, 1), kiahk.coptic)
        assertEquals(ChurchSeason.KIAHK, kiahk.season)
        assertEquals(28, kiahk.daysToNativity)
        assertEquals(ChurchSeason.NATIVITY_FAST, day(2026, 11, 30).season)
        assertEquals(ChurchSeason.HOLY_WEEK, day(2025, 4, 15).season)
        assertEquals(ChurchSeason.RESURRECTION, day(2025, 4, 20).season)
        assertEquals(ChurchSeason.HOLY_FIFTY, day(2025, 5, 1).season)
        assertEquals(ChurchSeason.GREAT_LENT, day(2025, 3, 10).season)
        assertEquals(ChurchSeason.VIRGIN_FAST, day(2025, 8, 10).season)
        assertEquals(ChurchSeason.APOSTLES_FAST, day(2025, 6, 20).season)
    }
}
