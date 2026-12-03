package com.mina.agpeya

import com.mina.agpeya.data.PrayerPreference
import com.mina.agpeya.data.ReaderFontSettings
import com.mina.agpeya.data.PrayerLanguage

data class SettingsDraft(
    val prayers: List<PrayerPreference>,
    val font: ReaderFontSettings,
    val pagedReading: Boolean = false,
    val prayerLanguage: PrayerLanguage = PrayerLanguage.ARABIC,
) {
    fun updatePrayer(key: String, transform: (PrayerPreference) -> PrayerPreference) =
        copy(prayers = prayers.map { if (it.key == key) transform(it) else it })

    fun applyToAll(key: String): SettingsDraft {
        val source = prayers.first { it.key == key }
        return copy(prayers = prayers.map {
            if (it.key == key) it else it.copy(
                enabled = source.enabled,
                volume = source.volume,
                soundUri = source.soundUri,
                psalmMode = source.psalmMode,
                psalmCount = source.psalmCount,
                fixedPsalmKeys = source.fixedPsalmKeys,
            )
        })
    }
}
