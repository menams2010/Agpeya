package com.mina.agpeya

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mina.agpeya.data.PrayerDatabase
import com.mina.agpeya.data.PrayerLanguage
import com.mina.agpeya.data.PrayerTextRepository
import com.mina.agpeya.data.PrayerTranslationPack
import com.mina.agpeya.domain.PsalmSelector
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EnglishTranslationTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val dao = PrayerDatabase.get(context).prayerDao()

    @Test
    fun bundledEnglishCoversEveryPrayerAndPreservesCanonicalIdentity() = runBlocking {
        val texts = PrayerTextRepository(dao)
        assertEquals(PrayerLanguage.entries.toSet(), texts.availableLanguages())
        val groups = dao.getPrayerGroups()
        assertEquals(20, groups.size)
        val keys = mutableSetOf<String>()
        groups.forEach { group ->
            val canonical = dao.getSections(group)
            val (title, translated) = texts.translate(group, canonical, PrayerLanguage.ENGLISH)
            assertTrue(title.isNotBlank())
            assertEquals(canonical.size, translated.size)
            canonical.zip(translated).forEach { (arabic, english) ->
                keys += arabic.key
                assertEquals(arabic.id, english.id)
                assertEquals(arabic.key, english.key)
                assertEquals(arabic.prayer, english.prayer)
                assertEquals(arabic.position, english.position)
                assertTrue(english.title.isNotBlank())
                assertTrue(english.content.isNotBlank())
                assertFalse(Regex("[\\u0600-\\u06ff]").containsMatchIn(english.title + english.content))
                if (english.key.startsWith("psalm_")) {
                    assertTrue(english.displayTitle.contains(" — "))
                }
            }
            assertEquals(canonical, texts.translate(group, canonical, PrayerLanguage.ARABIC).second)
        }
        assertEquals(140, keys.size)
    }

    @Test
    fun combinedAndSplitSectionsKeepTheirCorrectBoundaries() = runBlocking {
        val pack = PrayerTranslationPack.fromDatabase(
            dao.getEnglishTexts(), dao.getEnglishTitles(), dao.getTranslationMetadata(),
            dao.getPrayerGroups().associateWith { key -> dao.getSections(key) },
        )
        val canonical = dao.getPrayerGroups().flatMap { dao.getSections(it) }.associateBy { it.key }
        fun content(key: String) = pack.translate(canonical.getValue(key)).content

        assertTrue(content("kneel_down").contains("From St. Paul"))
        assertTrue(content("kneel_down").contains("One is God"))
        assertTrue(content("prime_absolution").contains("O’ Giver of light"))
        assertTrue(content("children_of_the_light").contains("Let God rise"))
        assertTrue(content("psalm_118").startsWith("(1) "))
        assertTrue(content("psalm_118").contains("(22) "))
        assertTrue(content("psalm_118_from_20").startsWith("(20) "))
        assertFalse(content("psalm_118_from_20").contains("(19) "))
        assertTrue(content("psalm_118_from_20").contains("(22) "))
        assertFalse(content("compline_pieces").contains("Lord, by Your grace protect us"))
        assertTrue(content("accord_o_lord").startsWith("Lord, by Your grace protect us"))
        assertEquals("Psalm 50 (51)", pack.translate(canonical.getValue("psalm_50")).title)
        assertEquals("Psalm 56 (57)", pack.translate(canonical.getValue("psalm_65")).title)

        val prime = dao.getSections("Prime")
        val introductory = prime.single { it.key == "psalm_50" }
        assertFalse(PsalmSelector.isSelectablePsalm(introductory))
        assertTrue(pack.translate(introductory).content.startsWith("Have mercy upon me"))
    }
}
