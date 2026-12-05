package com.mina.agpeya.events

import com.mina.agpeya.data.PrayerCatalog
import com.mina.agpeya.R
import java.util.UUID

internal class EventValidationException(val stringId: Int) : IllegalArgumentException()
internal class EventStateException(val stringId: Int) : IllegalStateException()

data class EventPrayer(val key: String, val offsetMinutes: Int)

data class PrayerEvent(
    val id: String,
    val hostId: String,
    val title: String,
    val startsAt: Long,
    val prayers: List<EventPrayer>,
    val eventReminderMinutes: Int,
    val prayerReminders: Boolean,
    val cancelled: Boolean = false,
) {
    fun validate(): PrayerEvent {
        if (!ID.matches(id)) throw EventValidationException(R.string.events_invalid_id)
        if (hostId.isBlank() || hostId.length > 128) throw EventValidationException(R.string.events_invalid_host)
        if (title.isBlank() || title.length > 100) throw EventValidationException(R.string.events_invalid_title)
        if (startsAt !in 1..MAX_TIMESTAMP) throw EventValidationException(R.string.events_invalid_start)
        if (prayers.size !in 1..9 || prayers.map { it.key }.distinct().size != prayers.size)
            throw EventValidationException(R.string.events_invalid_prayer_selection)
        if (!prayers.all { PrayerCatalog.isGatheringPrayer(it.key) && it.offsetMinutes in 0..1440 })
            throw EventValidationException(R.string.events_invalid_prayer_offset)
        if (!prayers.zipWithNext().all { (a, b) -> a.offsetMinutes <= b.offsetMinutes })
            throw EventValidationException(R.string.events_invalid_prayer_order)
        if (prayers.first().offsetMinutes != 0) throw EventValidationException(R.string.events_first_prayer_zero)
        if (eventReminderMinutes !in REMINDER_OPTIONS) throw EventValidationException(R.string.events_invalid_reminder)
        return this
    }

    fun reminders(): List<EventReminder> {
        if (cancelled) return emptyList()
        return buildList {
            if (eventReminderMinutes >= 0) {
                add(EventReminder(id, "event", startsAt - eventReminderMinutes * 60_000L, null))
            }
            if (prayerReminders) prayers.forEach {
                add(EventReminder(id, it.key, startsAt + it.offsetMinutes * 60_000L, it.key))
            }
        }
    }

    val endsAt: Long get() = startsAt + prayers.maxOf { it.offsetMinutes } * 60_000L

    companion object {
        val REMINDER_OPTIONS = listOf(-1, 0, 5, 15, 30, 60)
        const val MAX_TIMESTAMP = 253402214400000L
        private val ID = Regex("[a-f0-9]{32}")
        fun newId(): String = UUID.randomUUID().toString().replace("-", "")
        fun invitationCode(text: String): String = text.trim().lowercase(java.util.Locale.ROOT).also {
            if (!ID.matches(it)) throw EventValidationException(R.string.events_invalid_invitation)
        }
    }
}

data class JoinedEvent(
    val event: PrayerEvent,
    val remindersEnabled: Boolean = true,
    val syncedAt: Long,
)

data class EventReminder(val eventId: String, val key: String, val at: Long, val prayerKey: String?)
