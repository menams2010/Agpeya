package com.mina.agpeya.events

import com.mina.agpeya.data.PrayerCatalog
import com.mina.agpeya.R
import java.util.Calendar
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
        if (!prayers.all { PrayerCatalog.isGatheringPrayer(it.key) && it.offsetMinutes in 0..MAX_OFFSET })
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

    /** The last prayer has started by then and has had [PRAYER_MINUTES] to finish. */
    val endsAt: Long get() = startsAt + (prayers.maxOf { it.offsetMinutes } + PRAYER_MINUTES) * 60_000L

    fun startOf(prayer: EventPrayer): Long = startsAt + prayer.offsetMinutes * 60_000L

    companion object {
        /** How long one prayer is taken to last, both for the end of a gathering and between suggested times. */
        const val PRAYER_MINUTES = 30
        const val MAX_OFFSET = 1440
        val REMINDER_OPTIONS = listOf(-1, 0, 5, 15, 30, 60)
        const val MAX_TIMESTAMP = 253402214400000L
        private val ID = Regex("[a-f0-9]{32}")
        fun newId(): String = UUID.randomUUID().toString().replace("-", "")
        fun invitationCode(text: String): String = text.trim().lowercase(java.util.Locale.ROOT).also {
            if (!ID.matches(it)) throw EventValidationException(R.string.events_invalid_invitation)
        }
    }
}

/** The gathering running at [now], or null. */
internal fun List<PrayerEvent>.liveAt(now: Long): PrayerEvent? =
    firstOrNull { !it.cancelled && it.startsAt <= now && now < it.endsAt }

/** The first gathering that starts after [now], or null. */
internal fun List<PrayerEvent>.nextAfter(now: Long): PrayerEvent? =
    filter { !it.cancelled && it.startsAt > now }.minByOrNull { it.startsAt }

/** The prayer being prayed at [now]: the last one that has started. */
internal fun PrayerEvent.prayerAt(now: Long): EventPrayer = prayers.lastOrNull { startOf(it) <= now } ?: prayers.first()

/** How much of each prayer has passed at [now], from 0 to 1; the last one runs to the end of the gathering. */
internal fun PrayerEvent.progressAt(now: Long): List<Float> = prayers.mapIndexed { index, prayer ->
    val start = startOf(prayer)
    val end = prayers.getOrNull(index + 1)?.let(::startOf) ?: endsAt
    when {
        now >= end -> 1f
        now <= start -> 0f
        else -> (now - start).toFloat() / (end - start)
    }
}

/** The first prayer that starts after [now], or null. */
internal fun PrayerEvent.prayerAfter(now: Long): EventPrayer? = prayers.firstOrNull { startOf(it) > now }

/**
 * Adds a prayer in Agpeya order, the only order the sharing service accepts, [PrayerEvent.PRAYER_MINUTES] after
 * the one before it. Later prayers move only when they would otherwise start too soon.
 */
internal fun List<EventPrayer>.adding(key: String): List<EventPrayer> {
    if (any { it.key == key }) return this
    val order = PrayerCatalog.gatheringPrayers.map { it.key }
    val before = filter { order.indexOf(it.key) < order.indexOf(key) }
    val result = before.toMutableList()
    result += EventPrayer(key, before.lastOrNull()?.let { (it.offsetMinutes + PrayerEvent.PRAYER_MINUTES).coerceAtMost(PrayerEvent.MAX_OFFSET) } ?: 0)
    drop(before.size).forEach {
        val earliest = (result.last().offsetMinutes + PrayerEvent.PRAYER_MINUTES).coerceAtMost(PrayerEvent.MAX_OFFSET)
        result += it.copy(offsetMinutes = maxOf(it.offsetMinutes, earliest))
    }
    return result
}

/** Removes a prayer; the second value is how many minutes later the gathering starts when it was the first one. */
internal fun List<EventPrayer>.removing(key: String): Pair<List<EventPrayer>, Int> {
    val left = filterNot { it.key == key }
    val shift = left.firstOrNull()?.offsetMinutes ?: 0
    return left.map { it.copy(offsetMinutes = it.offsetMinutes - shift) } to shift
}

/** Minutes from [startsAt] to the next time the clock shows [hour]:[minute]. */
internal fun offsetUntil(startsAt: Long, hour: Int, minute: Int): Int {
    val calendar = Calendar.getInstance().apply {
        timeInMillis = startsAt
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
        if (timeInMillis < startsAt) add(Calendar.DAY_OF_MONTH, 1)
    }
    return ((calendar.timeInMillis - startsAt) / 60_000L).toInt()
}

data class JoinedEvent(
    val event: PrayerEvent,
    val remindersEnabled: Boolean = true,
    val syncedAt: Long,
    /** Kept off the home screen on this device only; it stays in the gatherings page and its reminders still work. */
    val hidden: Boolean = false,
)

/** The gatherings the home screen may show. */
internal fun List<JoinedEvent>.shownOnHome(): List<PrayerEvent> = filterNot { it.hidden }.map { it.event }

data class EventReminder(val eventId: String, val key: String, val at: Long, val prayerKey: String?)
