package com.mina.agpeya.events

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import com.mina.agpeya.R
import com.mina.agpeya.data.AgpeyaRemoteConfig
import java.util.Calendar
import java.util.TimeZone

private val Context.eventUsageDataStore by preferencesDataStore(
    name = "prayer_event_usage",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

internal data class EventUsage(
    val day: Long = 0,
    val reads: Int = 0,
    val writes: Int = 0,
    val lastRefresh: Long = 0,
    val blockedUntilUtc: Long = 0,
)

internal data class EventLimits(
    val dailyReads: Int = DEFAULT_DAILY_READS,
    val dailyWrites: Int = DEFAULT_DAILY_WRITES,
    val automaticRefreshMinutes: Int = DEFAULT_AUTOMATIC_REFRESH_MINUTES,
    val manualRefreshSeconds: Int = DEFAULT_MANUAL_REFRESH_SECONDS,
) {
    val automaticRefreshMs: Long get() = automaticRefreshMinutes * 60_000L
    val manualRefreshMs: Long get() = manualRefreshSeconds * 1_000L

    companion object {
        const val DEFAULT_DAILY_READS = 200
        const val DEFAULT_DAILY_WRITES = 20
        const val DEFAULT_AUTOMATIC_REFRESH_MINUTES = 15
        const val DEFAULT_MANUAL_REFRESH_SECONDS = 60

        /** Clamps remote values so a typo can neither disable the guard nor lock users out for days. */
        fun of(dailyReads: Long, dailyWrites: Long, automaticRefreshMinutes: Long, manualRefreshSeconds: Long) =
            EventLimits(
                dailyReads.coerceIn(1, 1_000).toInt(),
                dailyWrites.coerceIn(1, 100).toInt(),
                automaticRefreshMinutes.coerceIn(5, 1_440).toInt(),
                manualRefreshSeconds.coerceIn(30, 3_600).toInt(),
            )

        fun current(context: Context): EventLimits = of(
            AgpeyaRemoteConfig.long(context, AgpeyaRemoteConfig.EVENTS_DAILY_READS, DEFAULT_DAILY_READS.toLong()),
            AgpeyaRemoteConfig.long(context, AgpeyaRemoteConfig.EVENTS_DAILY_WRITES, DEFAULT_DAILY_WRITES.toLong()),
            AgpeyaRemoteConfig.long(
                context, AgpeyaRemoteConfig.EVENTS_AUTO_REFRESH_MINUTES, DEFAULT_AUTOMATIC_REFRESH_MINUTES.toLong(),
            ),
            AgpeyaRemoteConfig.long(
                context, AgpeyaRemoteConfig.EVENTS_MANUAL_REFRESH_SECONDS, DEFAULT_MANUAL_REFRESH_SECONDS.toLong(),
            ),
        )
    }
}

internal object EventUsagePolicy {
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

    fun reserve(
        usage: EventUsage,
        now: Long,
        reads: Int,
        writes: Int,
        limits: EventLimits = EventLimits(),
    ): EventUsage {
        require(reads in 0..limits.dailyReads && writes in 0..limits.dailyWrites)
        val today = current(usage, now)
        if (now < today.blockedUntilUtc) throw EventStateException(R.string.events_quota_paused)
        if (today.reads > limits.dailyReads - reads || today.writes > limits.dailyWrites - writes)
            throw EventStateException(R.string.events_device_quota)
        return today.copy(reads = today.reads + reads, writes = today.writes + writes)
    }

    fun refreshAllowed(usage: EventUsage, now: Long, manual: Boolean, limits: EventLimits = EventLimits()): Boolean {
        val interval = if (manual) limits.manualRefreshMs else limits.automaticRefreshMs
        return usage.lastRefresh == 0L || (now >= usage.lastRefresh && now - usage.lastRefresh >= interval)
    }
}

internal class EventUsageGuard(context: Context) {
    private val appContext = context.applicationContext
    private val store = appContext.eventUsageDataStore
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
        val limits = EventLimits.current(appContext)
        update { EventUsagePolicy.reserve(it, System.currentTimeMillis(), reads, writes, limits) }
    }

    suspend fun beginRefresh(manual: Boolean): Boolean {
        val limits = EventLimits.current(appContext)
        var allowed = false
        update {
            val now = System.currentTimeMillis()
            val today = EventUsagePolicy.current(it, now)
            allowed = EventUsagePolicy.refreshAllowed(today, now, manual, limits)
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
