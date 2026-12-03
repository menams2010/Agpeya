package com.mina.agpeya.data

class PrayerTranslationPack private constructor(
    private val prayerTitles: Map<String, String>,
    private val sections: Map<String, Pair<String, String>>,
) {
    fun titleFor(prayerKey: String): String = prayerTitles.getValue(prayerKey)

    fun translate(section: PrayerSection): PrayerSection {
        val (title, content) = sections.getValue(section.key)
        return section.copy(title = title, content = content)
    }

    companion object {
        fun fromDatabase(
            texts: List<EnglishPrayerText>,
            titles: List<EnglishPrayerTitle>,
            metadata: List<TranslationMetadata>,
            canonical: Map<String, List<PrayerSection>>,
        ): PrayerTranslationPack {
            val info = metadata.associate { it.key to it.value }
            require(info["version"] == "1") { "Unsupported prayer translation version" }
            require(info["language"] == "ENGLISH") { "Expected English prayer translations" }
            require(!info["source"].isNullOrBlank()) { "Translation source is required" }
            require(!info["permission"].isNullOrBlank()) { "Translation permission is required" }
            require(titles.size == canonical.size && titles.map { it.prayer }.toSet() == canonical.keys) {
                "Translation must cover every prayer group exactly"
            }
            val keys = canonical.values.flatten().map { it.key }.toSet()
            require(texts.size == keys.size && texts.map { it.key }.toSet() == keys) {
                "Translation must cover every section key exactly"
            }
            val prayerTitles = titles.associate {
                require(it.title.isNotBlank()) { "Missing prayer title: ${it.prayer}" }
                it.prayer to it.title
            }
            val sections = texts.associate {
                require(it.title.isNotBlank() && it.content.isNotBlank() && it.provenance.isNotBlank()) {
                    "Empty translation or provenance: ${it.key}"
                }
                it.key to (it.title to it.content)
            }
            return PrayerTranslationPack(prayerTitles, sections)
        }
    }
}
