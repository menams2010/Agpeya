package com.mina.agpeya.data

import android.content.Context
import androidx.core.content.edit
import java.util.Calendar
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** How far a prayer was read today: [part] of [total] parts (1-based). */
data class PrayerProgress(val part: Int, val total: Int)

/** Hours prayed per day (yyyymmdd) and today's reading progress per hour. */
data class HistorySnapshot(
    val prayed: Map<Int, Set<String>> = emptyMap(),
    val progress: Map<String, PrayerProgress> = emptyMap(),
    val favourites: Set<String> = emptySet(),
) {
    fun prayedOn(day: Int): Set<String> = prayed[day].orEmpty()

    /** Days in a row, ending today (or yesterday when nothing is prayed yet today), with a prayed hour. */
    fun streak(today: Int = dayKey()): Int {
        var day = if (prayedOn(today).isEmpty()) previousDay(today) else today
        var count = 0
        while (prayedOn(day).isNotEmpty()) {
            count++
            day = previousDay(day)
        }
        return count
    }

    /** Prayed hours per day for the [days] days ending today, oldest first. */
    fun recent(days: Int, today: Int = dayKey()): List<Pair<Int, Int>> {
        val result = ArrayList<Pair<Int, Int>>(days)
        var day = today
        repeat(days) {
            result += day to prayedOn(day).size
            day = previousDay(day)
        }
        return result.reversed()
    }

    val totalPrayed: Int get() = prayed.values.sumOf { it.size }

    /** The hour prayed on the most days, or null before any. */
    val mostPrayed: String?
        get() = prayed.values.flatten().groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
}

internal fun dayKey(calendar: Calendar = Calendar.getInstance()): Int =
    calendar.get(Calendar.YEAR) * 10000 + (calendar.get(Calendar.MONTH) + 1) * 100 + calendar.get(Calendar.DAY_OF_MONTH)

internal fun previousDay(day: Int): Int {
    val calendar = Calendar.getInstance()
    calendar.clear()
    calendar.set(day / 10000, day / 100 % 100 - 1, day % 100)
    calendar.add(Calendar.DAY_OF_MONTH, -1)
    return dayKey(calendar)
}

/** Kept on the phone only: the hours read to their last part, and how far each hour got today. */
object PrayerHistory {
    private const val FILE = "agpeya_history"
    private const val PRAYED = "prayed"
    private const val PROGRESS = "progress_"
    private const val FAVOURITES = "favourites"
    private val state = MutableStateFlow<HistorySnapshot?>(null)

    fun snapshot(context: Context): StateFlow<HistorySnapshot?> {
        if (state.value == null) state.value = load(context)
        return state.asStateFlow()
    }

    private fun preferences(context: Context) =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    private fun load(context: Context): HistorySnapshot {
        val preferences = preferences(context)
        val today = dayKey()
        val prayed = preferences.getStringSet(PRAYED, emptySet()).orEmpty()
            .mapNotNull { entry ->
                val (day, key) = entry.split('|', limit = 2).takeIf { it.size == 2 } ?: return@mapNotNull null
                day.toIntOrNull()?.let { it to key }
            }
            .groupBy({ it.first }, { it.second })
            .mapValues { it.value.toSet() }
        val progress = preferences.all.filterKeys { it.startsWith(PROGRESS) }.mapNotNull { (name, value) ->
            val parts = (value as? String)?.split('|')?.mapNotNull(String::toIntOrNull) ?: return@mapNotNull null
            if (parts.size != 3 || parts[0] != today) return@mapNotNull null
            name.removePrefix(PROGRESS) to PrayerProgress(parts[1], parts[2])
        }.toMap()
        return HistorySnapshot(prayed, progress, preferences.getStringSet(FAVOURITES, emptySet()).orEmpty().toSet())
    }

    /** Records that [prayerKey] reached [part] of [total]; reaching the last part marks the hour prayed. */
    fun record(context: Context, prayerKey: String, part: Int, total: Int) {
        if (total <= 0) return
        val today = dayKey()
        val current = state.value ?: load(context)
        val previous = current.progress[prayerKey]
        val furthest = maxOf(part, previous?.part ?: 0).coerceAtMost(total)
        val finished = furthest >= total && prayerKey !in current.prayedOn(today)
        if (previous?.part == furthest && previous.total == total && !finished) return
        val preferences = preferences(context)
        val editor = preferences.edit().putString(PROGRESS + prayerKey, "$today|$furthest|$total")
        var prayed = current.prayed
        if (finished) {
            prayed = prayed + (today to (current.prayedOn(today) + prayerKey))
            val stored = preferences.getStringSet(PRAYED, emptySet()).orEmpty() + "$today|$prayerKey"
            editor.putStringSet(PRAYED, stored)
        }
        editor.apply()
        state.value = current.copy(prayed = prayed, progress = current.progress + (prayerKey to PrayerProgress(furthest, total)))
    }

    fun toggleFavourite(context: Context, prayerKey: String) {
        val current = state.value ?: load(context)
        val favourites = if (prayerKey in current.favourites) current.favourites - prayerKey else current.favourites + prayerKey
        preferences(context).edit { putStringSet(FAVOURITES, favourites) }
        state.value = current.copy(favourites = favourites)
    }
}
