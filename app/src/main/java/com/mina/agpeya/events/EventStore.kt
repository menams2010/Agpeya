package com.mina.agpeya.events

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.eventDataStore by preferencesDataStore(
    name = "prayer_events",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

object EventCodec {
    fun encode(events: List<JoinedEvent>): String = JSONArray().apply {
        events.forEach { joined ->
            put(JSONObject().apply {
                val event = joined.event
                put("id", event.id)
                put("hostId", event.hostId)
                put("title", event.title)
                put("startsAt", event.startsAt)
                put("prayers", JSONArray().apply {
                    event.prayers.forEach { prayer ->
                        put(JSONObject().put("key", prayer.key).put("offsetMinutes", prayer.offsetMinutes))
                    }
                })
                put("eventReminderMinutes", event.eventReminderMinutes)
                put("prayerReminders", event.prayerReminders)
                put("cancelled", event.cancelled)
                put("remindersEnabled", joined.remindersEnabled)
                put("syncedAt", joined.syncedAt)
                put("hidden", joined.hidden)
            })
        }
    }.toString()

    fun decode(value: String): List<JoinedEvent> {
        val array = JSONArray(value)
        return (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            val prayers = item.getJSONArray("prayers")
            JoinedEvent(
                PrayerEvent(
                    id = item.getString("id"),
                    hostId = item.getString("hostId"),
                    title = item.getString("title"),
                    startsAt = item.getLong("startsAt"),
                    prayers = (0 until prayers.length()).map {
                        val prayer = prayers.getJSONObject(it)
                        EventPrayer(prayer.getString("key"), prayer.getLong("offsetMinutes").also { offset ->
                            require(offset in 0..1440) { "Invalid prayer offset" }
                        }.toInt())
                    },
                    eventReminderMinutes = item.getLong("eventReminderMinutes").also { minutes ->
                        require(minutes in -1..60) { "Invalid reminder offset" }
                    }.toInt(),
                    prayerReminders = item.getBoolean("prayerReminders"),
                    cancelled = item.getBoolean("cancelled"),
                ).validate(),
                remindersEnabled = item.getBoolean("remindersEnabled"),
                syncedAt = item.getLong("syncedAt"),
                hidden = item.optBoolean("hidden", false), // absent in gatherings saved by older versions
            )
        }.also { events ->
            require(events.map { it.event.id }.distinct().size == events.size) { "Duplicate event IDs" }
        }
    }
}

class EventStore(context: Context) {
    private val store = context.applicationContext.eventDataStore
    private val key = stringPreferencesKey("joined_events")
    val events = store.data.map { EventCodec.decode(it[key] ?: "[]") }

    suspend fun current(): List<JoinedEvent> = events.first()

    suspend fun save(joined: JoinedEvent) {
        joined.event.validate()
        store.edit { preferences ->
            val events = EventCodec.decode(preferences[key] ?: "[]")
            val cutoff = System.currentTimeMillis() - ENDED_RETENTION_MS
            preferences[key] = EventCodec.encode(
                events.filterNot { it.event.id == joined.event.id || it.event.endsAt < cutoff } + joined,
            )
        }
    }

    suspend fun remove(id: String) {
        store.edit { preferences ->
            preferences[key] = EventCodec.encode(
                EventCodec.decode(preferences[key] ?: "[]").filterNot { it.event.id == id },
            )
        }
    }

    private companion object {
        /** Ended or cancelled events stay visible for a week, then are dropped on the next save. */
        const val ENDED_RETENTION_MS = 7L * 24 * 60 * 60 * 1000
    }
}
