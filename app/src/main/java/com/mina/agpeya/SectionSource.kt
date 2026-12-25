package com.mina.agpeya

import androidx.compose.runtime.staticCompositionLocalOf
import com.mina.agpeya.data.PrayerSection
import kotlinx.coroutines.flow.Flow

/** Prayer parts for the home layouts that show them: listing, searching, and opening a prayer at a part. */
interface SectionSource {
    /** The parts the prayer opens with now: its psalms follow the hour's psalm settings, and change with them. */
    fun sectionsFor(prayerKey: String): Flow<List<PrayerSection>>

    /** Matches as (prayer key, part). */
    suspend fun searchPrayers(query: String): List<Pair<String, PrayerSection>>

    fun openPrayerAt(prayerKey: String, sectionId: Int)
}

/** The app's prayer parts, for the previews of the designs that show them. */
internal val LocalSectionSource = staticCompositionLocalOf<SectionSource?> { null }

/** The parts of [source] to look at only: opening one goes to [onOpenPrayer], as every tap in a preview does. */
internal class PreviewSections(private val source: SectionSource, private val onOpenPrayer: (String) -> Unit) : SectionSource by source {
    override fun openPrayerAt(prayerKey: String, sectionId: Int) = onOpenPrayer(prayerKey)
}

/** A part the reader should open at, set just before a prayer opens. */
internal object ReaderStart {
    private var pending: Pair<String, Int>? = null

    fun set(prayerKey: String, sectionId: Int) {
        pending = prayerKey to sectionId
    }

    fun take(prayerKey: String): Int? = pending?.takeIf { it.first == prayerKey }?.second.also { pending = null }
}
