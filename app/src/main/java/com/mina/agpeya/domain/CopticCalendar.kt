package com.mina.agpeya.domain

import java.util.Calendar

/** A day in the Coptic calendar. [month] is 1..13 (13 = the little month, Nasie). */
data class CopticDate(val year: Int, val month: Int, val day: Int)

/** Church seasons and fasts the home layouts can show. */
enum class ChurchSeason {
    NONE,
    WEDNESDAY_FRIDAY_FAST,
    NATIVITY_FAST,
    KIAHK,
    NATIVITY,
    THEOPHANY,
    JONAH_FAST,
    GREAT_LENT,
    HOLY_WEEK,
    RESURRECTION,
    HOLY_FIFTY,
    APOSTLES_FAST,
    VIRGIN_FAST,
}

/** Fixed feasts and commemorations, by Coptic month and day. */
enum class CopticFeast(val month: Int, val day: Int) {
    NAYROUZ(1, 1),
    CROSS(1, 17),
    ARCHANGEL_MICHAEL(3, 12),
    MERCURIUS(3, 25),
    NATIVITY(4, 29),
    STEPHEN(5, 1),
    CIRCUMCISION(5, 6),
    THEOPHANY(5, 11),
    CANA(5, 13),
    ANTONY(5, 22),
    PRESENTATION(6, 8),
    ANNUNCIATION(7, 29),
    GEORGE(8, 23),
    MARK(8, 30),
    ENTRY_INTO_EGYPT(9, 24),
    PETER_AND_PAUL(11, 5),
    TRANSFIGURATION(12, 13),
    ASSUMPTION(12, 16),
}

/** What the calendar says about one day. */
data class ChurchDay(
    val coptic: CopticDate,
    val season: ChurchSeason,
    val feast: CopticFeast?,
    /** Monthly commemoration (the Virgin on the 21st, Archangel Michael on the 12th) when no feast. */
    val monthly: CopticFeast?,
    val daysToNativity: Int,
    val daysToEaster: Int,
)

object CopticCalendar {
    private const val COPTIC_EPOCH = 1825030

    fun gregorianToJdn(year: Int, month: Int, day: Int): Int {
        val a = (14 - month) / 12
        val y = year + 4800 - a
        val m = month + 12 * a - 3
        return day + (153 * m + 2) / 5 + 365 * y + y / 4 - y / 100 + y / 400 - 32045
    }

    private fun julianToJdn(year: Int, month: Int, day: Int): Int {
        val a = (14 - month) / 12
        val y = year + 4800 - a
        val m = month + 12 * a - 3
        return day + (153 * m + 2) / 5 + 365 * y + y / 4 - 32083
    }

    fun copticToJdn(date: CopticDate): Int =
        COPTIC_EPOCH - 1 + 365 * (date.year - 1) + date.year / 4 + 30 * (date.month - 1) + date.day

    /** Gregorian date of a Julian Day Number as yyyymmdd. */
    fun jdnToDayKey(jdn: Int): Int {
        val a = jdn + 32044
        val b = (4 * a + 3) / 146097
        val c = a - 146097 * b / 4
        val d = (4 * c + 3) / 1461
        val e = c - 1461 * d / 4
        val m = (5 * e + 2) / 153
        val day = e - (153 * m + 2) / 5 + 1
        val month = m + 3 - 12 * (m / 10)
        val year = 100 * b + d - 4800 + m / 10
        return year * 10000 + month * 100 + day
    }

    fun fromJdn(jdn: Int): CopticDate {
        val year = (4 * (jdn - COPTIC_EPOCH) + 1463) / 1461
        val month = 1 + (jdn - copticToJdn(CopticDate(year, 1, 1))) / 30
        val day = jdn + 1 - copticToJdn(CopticDate(year, month, 1))
        return CopticDate(year, month, day)
    }

    /** Coptic (Alexandrian) Easter for a Gregorian year, as a Julian Day Number. */
    fun easterJdn(gregorianYear: Int): Int {
        val a = gregorianYear % 4
        val b = gregorianYear % 7
        val c = gregorianYear % 19
        val d = (19 * c + 15) % 30
        val e = (2 * a + 4 * b - d + 34) % 7
        val month = (d + e + 114) / 31
        val day = (d + e + 114) % 31 + 1
        return julianToJdn(gregorianYear, month, day)
    }

    fun today(calendar: Calendar = Calendar.getInstance()): ChurchDay = day(
        gregorianToJdn(
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH) + 1,
            calendar.get(Calendar.DAY_OF_MONTH),
        ),
        calendar.get(Calendar.YEAR),
    )

    fun day(jdn: Int, gregorianYear: Int): ChurchDay {
        val coptic = fromJdn(jdn)
        var easter = easterJdn(gregorianYear)
        if (easter + 50 < jdn) easter = easterJdn(gregorianYear + 1)
        val feast = CopticFeast.entries.firstOrNull { it.month == coptic.month && it.day == coptic.day }
        val monthly = when {
            feast != null -> null
            coptic.day == 21 -> CopticFeast.ASSUMPTION
            coptic.day == 12 -> CopticFeast.ARCHANGEL_MICHAEL
            else -> null
        }
        var nativity = copticToJdn(CopticDate(coptic.year, 4, 29))
        if (nativity < jdn) nativity = copticToJdn(CopticDate(coptic.year + 1, 4, 29))
        val previousEaster = easterJdn(gregorianYear).let { if (it > jdn) easterJdn(gregorianYear - 1) else it }
        return ChurchDay(
            coptic = coptic,
            season = season(jdn, coptic, easter, previousEaster),
            feast = feast,
            monthly = monthly,
            daysToNativity = nativity - jdn,
            daysToEaster = easter - jdn,
        )
    }

    private fun season(jdn: Int, coptic: CopticDate, easter: Int, previousEaster: Int): ChurchSeason {
        val sincePrevious = jdn - previousEaster
        val untilEaster = easter - jdn
        val md = coptic.month * 100 + coptic.day
        val dayOfWeek = (jdn + 1) % 7 // 0 = Sunday
        return when {
            untilEaster == 0 || sincePrevious == 0 -> ChurchSeason.RESURRECTION
            sincePrevious in 1..49 -> ChurchSeason.HOLY_FIFTY
            untilEaster in 1..7 -> ChurchSeason.HOLY_WEEK
            untilEaster in 8..55 -> ChurchSeason.GREAT_LENT
            untilEaster in 67..69 -> ChurchSeason.JONAH_FAST
            md == 429 -> ChurchSeason.NATIVITY
            md == 511 -> ChurchSeason.THEOPHANY
            md in 401..428 -> ChurchSeason.KIAHK
            md in 316..330 -> ChurchSeason.NATIVITY_FAST
            sincePrevious in 50..120 && md in 900..1104 -> ChurchSeason.APOSTLES_FAST
            md in 1201..1215 -> ChurchSeason.VIRGIN_FAST
            dayOfWeek == 3 || dayOfWeek == 5 -> ChurchSeason.WEDNESDAY_FRIDAY_FAST
            else -> ChurchSeason.NONE
        }
    }
}
