package com.mina.agpeya

import com.mina.agpeya.data.PrayerSection
import org.junit.Assert.assertEquals
import org.junit.Test

class PrayerSectionTest {
    @Test
    fun psalmTitleIncludesOpeningClause() {
        val section = section("psalm_22", "المزمور الثاني والعشرون ", "الرب يرعاني فلا يعوزني شئ. في مراع خضر يسكنني.")

        assertEquals("المزمور الثاني والعشرون — الرب يرعاني فلا يعوزني شئ", section.displayTitle)
        assertEquals("المزمور الثاني والعشرون ", section.title)
    }

    @Test
    fun longOpeningIsLimitedToSixWords() {
        val section = section("psalm_01", "المزمور الأول", "طوبى للرجل الذي لم يسلك في مشورة المنافقين.")

        assertEquals("المزمور الأول — طوبى للرجل الذي لم يسلك في…", section.displayTitle)
    }

    @Test
    fun verseMarkerIsNotPartOfOpening() {
        val section = section("psalm_118", "المزمور المائة والثامن عشر", "(1) طوباهم الذين بلا عيب في الطريق، السالكون في ناموس الرب.")

        assertEquals("المزمور المائة والثامن عشر — طوباهم الذين بلا عيب في الطريق", section.displayTitle)
    }

    @Test
    fun openingStopsAtActualAndEscapedNewlines() {
        listOf("\n", "\\n").forEach { newline ->
            val section = section("psalm_50", "المزمور الخمسون", "ارحمني يا الله${newline}اغسلني")

            assertEquals("المزمور الخمسون — ارحمني يا الله", section.displayTitle)
        }
    }

    @Test
    fun nonPsalmAndEmptyContentKeepOriginalTitle() {
        assertEquals("صلاة الشكر", section("thanksgiving", "صلاة الشكر", "فلنشكر").displayTitle)
        assertEquals("المزمور الأول", section("psalm_01", "المزمور الأول", "  ").displayTitle)
    }

    private fun section(key: String, title: String, content: String) =
        PrayerSection(1, "Prime", key, 1, title, content)
}
