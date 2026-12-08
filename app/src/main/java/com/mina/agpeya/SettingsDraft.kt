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

    /** Copies this hour's reminder switch, sound and volume to the other hours, keeping their times. */
    fun applyReminderToAll(key: String): SettingsDraft {
        val source = prayers.first { it.key == key }
        return copy(prayers = prayers.map {
            if (it.key == key) it else it.copy(
                enabled = source.enabled,
                volume = source.volume,
                soundUri = source.soundUri,
            )
        })
    }

    /** Copies this hour's psalm choices to the other hours, keeping each hour's current group. */
    fun applyPsalmsToAll(key: String): SettingsDraft {
        val source = prayers.first { it.key == key }
        return copy(prayers = prayers.map {
            if (it.key == key) it else it.copy(
                psalmMode = source.psalmMode,
                psalmCount = source.psalmCount,
                fixedPsalmKeys = source.fixedPsalmKeys,
            )
        })
    }
}
