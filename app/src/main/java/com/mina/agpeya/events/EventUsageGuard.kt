package com.mina.agpeya.events

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.mina.agpeya.R
import java.util.Calendar
import java.util.TimeZone

private val Context.eventUsageDataStore by preferencesDataStore(name = "prayer_event_usage")

internal data class EventUsage(
    val day: Long = 0,
    val reads: Int = 0,
    val writes: Int = 0,
    val lastRefresh: Long = 0,
    val blockedUntilUtc: Long = 0,
)

internal object EventUsagePolicy {
    const val DAILY_READS = 200
    const val DAILY_WRITES = 20
    const val AUTOMATIC_REFRESH_MS = 15 * 60_000L
    const val MANUAL_REFRESH_MS = 60_000L

    fun dayAt(now: Long): Long = Calendar.getInstance(TimeZone.getTimeZone("America/Los_Angeles")).run {
        timeInMillis = now
        get(Calendar.YEAR) * 1000L + get(Calendar.DAY_OF_YEAR)
    }

    fun current(usage: EventUsage, now: Long): EventUsage =
        if (dayAt(now) > usage.day) {
            EventUsage(
                day = dayAt(now),
                lastRefresh = usage.lastRefresh,
                blockedUntilUtc = usage.blockedUntilUtc,
            )
        } else usage

    fun reserve(usage: EventUsage, now: Long, reads: Int, writes: Int): EventUsage {
        require(reads in 0..DAILY_READS && writes in 0..DAILY_WRITES)
        val today = current(usage, now)
        if (now < today.blockedUntilUtc) throw EventStateException(R.string.events_quota_paused)
        if (today.reads > DAILY_READS - reads || today.writes > DAILY_WRITES - writes)
            throw EventStateException(R.string.events_device_quota)
        return today.copy(reads = today.reads + reads, writes = today.writes + writes)
    }

    fun refreshAllowed(usage: EventUsage, now: Long, manual: Boolean): Boolean {
        val interval = if (manual) MANUAL_REFRESH_MS else AUTOMATIC_REFRESH_MS
        return usage.lastRefresh == 0L || (now >= usage.lastRefresh && now - usage.lastRefresh >= interval)
    }
}

internal class EventUsageGuard(context: Context) {
    private val store = context.applicationContext.eventUsageDataStore
    private val day = longPreferencesKey("day")
    private val reads = intPreferencesKey("reads")
    private val writes = intPreferencesKey("writes")
    private val lastRefresh = longPreferencesKey("last_refresh")
    private val blockedUntilUtc = longPreferencesKey("blocked_until_utc")

    private suspend fun update(transform: (EventUsage) -> EventUsage) {
        store.edit { preferences ->
            val savedDay = preferences[day] ?: 0L
            val updated = transform(EventUsage(
                savedDay, preferences[reads] ?: 0, preferences[writes] ?: 0,
                preferences[lastRefresh] ?: 0L, preferences[blockedUntilUtc] ?: 0L,
            ))
            preferences[day] = updated.day
            preferences[reads] = updated.reads
            preferences[writes] = updated.writes
            preferences[lastRefresh] = updated.lastRefresh
            preferences[blockedUntilUtc] = updated.blockedUntilUtc
        }
    }

    suspend fun reserve(reads: Int, writes: Int = 0) {
        update { EventUsagePolicy.reserve(it, System.currentTimeMillis(), reads, writes) }
    }

    suspend fun beginRefresh(manual: Boolean): Boolean {
        var allowed = false
        update {
            val now = System.currentTimeMillis()
            val today = EventUsagePolicy.current(it, now)
            allowed = EventUsagePolicy.refreshAllowed(today, now, manual)
            if (manual && !allowed) throw EventStateException(R.string.events_refresh_wait)
            if (allowed) today.copy(lastRefresh = now) else today
        }
        return allowed
    }

    suspend fun pauseForQuota() {
        update {
            val now = System.currentTimeMillis()
            val nextUtcDay = (Math.floorDiv(now, MILLIS_PER_DAY) + 1) * MILLIS_PER_DAY
            it.copy(blockedUntilUtc = nextUtcDay)
        }
    }

    companion object {
        private const val MILLIS_PER_DAY = 86_400_000L
    }
}
