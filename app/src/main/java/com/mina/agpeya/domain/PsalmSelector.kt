package com.mina.agpeya.domain

import com.mina.agpeya.data.PrayerPreference
import com.mina.agpeya.data.PrayerSection
import com.mina.agpeya.data.PsalmMode
import kotlin.random.Random

data class PsalmSelection(
    val sections: List<PrayerSection>,
    val nextSequentialOffset: Int,
)

object PsalmSelector {
    /** Psalm 50 opens every hour and is never part of the selectable psalms. */
    private const val PRE_PRAYER_PSALM_KEY = "psalm_50"

    fun isSelectablePsalm(section: PrayerSection): Boolean =
        section.key.startsWith("psalm_") && section.key != PRE_PRAYER_PSALM_KEY

    fun select(
        sections: List<PrayerSection>,
        preference: PrayerPreference,
        dailySeed: Long,
    ): PsalmSelection {
        val psalms = sections.filter { isSelectablePsalm(it) }
        if (psalms.isEmpty()) return PsalmSelection(sections, preference.sequentialOffset)

        val count = preference.psalmCount.coerceIn(1, psalms.size)
        val selected = when (preference.psalmMode) {
            PsalmMode.RANDOM ->
                psalms.shuffled(Random(dailySeed xor preference.key.hashCode().toLong())).take(count)
            PsalmMode.SEQUENTIAL -> {
                val startOffset = preference.sequentialOffset % psalms.size
                psalms.drop(startOffset).take(count)
            }
            // A fixed choice that matches none of this hour's psalms falls back to all of them.
            PsalmMode.FIXED -> psalms.filter { it.key in preference.fixedPsalmKeys }.ifEmpty { psalms }
            PsalmMode.ALL -> psalms
        }
        val nextOffset = if (preference.psalmMode == PsalmMode.SEQUENTIAL) {
            val startOffset = preference.sequentialOffset % psalms.size
            if (startOffset + count >= psalms.size) 0 else startOffset + count
        } else {
            preference.sequentialOffset
        }
        val selectedIds = selected.mapTo(mutableSetOf()) { it.id }
        val result = sections.filter { section ->
            !section.key.startsWith("psalm_") ||
                section.key == PRE_PRAYER_PSALM_KEY ||
                section.id in selectedIds
        }
        return PsalmSelection(result, nextOffset)
    }
}
