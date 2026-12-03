package com.mina.agpeya.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class PrayerTextRepository(private val dao: PrayerDao) {
    private val mutex = Mutex()
    private var loaded = false
    private var english: PrayerTranslationPack? = null

    private suspend fun load() = mutex.withLock {
        if (!loaded) {
            english = withContext(Dispatchers.IO) {
                val canonical = dao.getPrayerGroups().associateWith { dao.getSections(it) }
                PrayerTranslationPack.fromDatabase(
                    dao.getEnglishTexts(), dao.getEnglishTitles(), dao.getTranslationMetadata(), canonical,
                )
            }
            loaded = true
        }
    }

    suspend fun availableLanguages(): Set<PrayerLanguage> {
        load()
        return if (english == null) setOf(PrayerLanguage.ARABIC) else PrayerLanguage.entries.toSet()
    }

    suspend fun translate(
        prayerKey: String,
        sections: List<PrayerSection>,
        language: PrayerLanguage,
    ): Pair<String, List<PrayerSection>> {
        if (language == PrayerLanguage.ARABIC) return PrayerCatalog.titleFor(prayerKey) to sections
        load()
        val pack = checkNotNull(english) { "English prayer texts are not bundled in this version" }
        return pack.titleFor(prayerKey) to sections.map(pack::translate)
    }
}
