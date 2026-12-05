package com.mina.agpeya

import com.mina.agpeya.data.EnglishPrayerText
import com.mina.agpeya.data.EnglishPrayerTitle
import com.mina.agpeya.data.PrayerSection
import com.mina.agpeya.data.PrayerTranslationPack
import com.mina.agpeya.data.PrayerPreference
import com.mina.agpeya.data.PsalmMode
import com.mina.agpeya.data.TranslationMetadata
import com.mina.agpeya.domain.PsalmSelector
import org.junit.Assert.*
import org.junit.Test

class PrayerTranslationPackTest {
    private val introductoryPsalm = PrayerSection(1, "Prime", "psalm_50", 1, "المزمور الخمسون", "نص")
    private val psalm = PrayerSection(2, "Prime", "psalm_01", 2, "المزمور الأول", "نص")
    private val closing = PrayerSection(3, "Prime", "closing", 3, "ختام", "نص")
    private val canonical = mapOf("Prime" to listOf(introductoryPsalm, psalm, closing))
    private val texts = canonical.values.flatten().map {
        EnglishPrayerText(it.key, "Test ${it.key}", "Opening words. More text.", "Original test data")
    }
    private val titles = listOf(EnglishPrayerTitle("Prime", "Test hour"))
    private val metadata = listOf(
        TranslationMetadata("version", "1"),
        TranslationMetadata("language", "ENGLISH"),
        TranslationMetadata("source", "Synthetic test fixture"),
        TranslationMetadata("permission", "Original test data"),
    )

    @Test
    fun translationsPreserveSectionIdentityAndShowOpeningWords() {
        val pack = PrayerTranslationPack.fromDatabase(texts, titles, metadata, canonical)
        val translated = pack.translate(psalm)
        assertEquals("Test hour", pack.titleFor("Prime"))
        assertEquals(psalm.copy(title = "Test psalm_01", content = "Opening words. More text."), translated)
        assertEquals("Test psalm_01 — Opening words", translated.displayTitle)
        assertEquals("المزمور الأول", psalm.title)
    }

    @Test
    fun canonicalPsalmSelectionPrecedesTranslation() {
        val preference = PrayerPreference("Prime", false, "06:00", 0.7f, PsalmMode.FIXED, 1, setOf("psalm_01"), 0)
        val selected = PsalmSelector.select(canonical.getValue("Prime"), preference, 1).sections
        val pack = PrayerTranslationPack.fromDatabase(texts, titles, metadata, canonical)
        assertEquals(listOf("psalm_50", "psalm_01", "closing"), selected.map(pack::translate).map { it.key })
    }

    @Test
    fun rejectsIncompleteExtraDuplicateAndBlankTranslations() {
        reject(texts = texts.dropLast(1))
        reject(texts = texts + texts.first().copy(key = "unknown"))
        reject(texts = texts.dropLast(1) + texts.first())
        reject(texts = texts.map { it.copy(content = " ") })
        reject(texts = texts.map { it.copy(title = "") })
        reject(texts = texts.map { it.copy(provenance = "") })
        reject(titles = emptyList())
        reject(titles = titles.map { it.copy(title = "") })
        reject(titles = titles + EnglishPrayerTitle("Unknown", "Unknown"))
    }

    @Test
    fun requiresSourcePermissionLanguageAndSupportedVersion() {
        listOf("source" to "", "permission" to " ", "language" to "ARABIC", "version" to "2").forEach { (key, value) ->
            reject(metadata = metadata.map { if (it.key == key) it.copy(value = value) else it })
        }
    }

    private fun reject(
        texts: List<EnglishPrayerText> = this.texts,
        titles: List<EnglishPrayerTitle> = this.titles,
        metadata: List<TranslationMetadata> = this.metadata,
    ) {
        assertThrows(IllegalArgumentException::class.java) {
            PrayerTranslationPack.fromDatabase(texts, titles, metadata, canonical)
        }
    }
}
