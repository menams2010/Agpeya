package com.mina.agpeya

import com.mina.agpeya.events.EventCodec
import com.mina.agpeya.events.EventPrayer
import com.mina.agpeya.events.JoinedEvent
import com.mina.agpeya.events.PrayerEvent
import com.mina.agpeya.events.prayerEventFromCloudFields
import com.mina.agpeya.events.toCloudFields
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class PrayerEventTest {
    private val event = PrayerEvent(
        "a".repeat(32), "host", "Prayer together", 1_900_000_000_000,
        listOf(EventPrayer("Prime", 0), EventPrayer("Terce", 30)),
        15, true,
    )

    @Test
    fun createsSeparateEventAndPrayerRemindersAtAbsoluteTimes() {
        event.validate()
        val reminders = event.reminders()
        assertEquals(3, reminders.size)
        assertEquals(event.startsAt - 15 * 60_000, reminders[0].at)
        assertNull(reminders[0].prayerKey)
        assertEquals(event.startsAt, reminders[1].at)
        assertEquals("Prime", reminders[1].prayerKey)
        assertEquals(event.startsAt + 30 * 60_000, reminders[2].at)
        assertEquals(3, reminders.map { it.key }.distinct().size)
    }

    @Test
    fun cancellationAndHostReminderChoicesAreRespected() {
        assertTrue(event.copy(cancelled = true).reminders().isEmpty())
        assertTrue(event.copy(eventReminderMinutes = -1, prayerReminders = false).reminders().isEmpty())
        assertEquals(2, event.copy(eventReminderMinutes = -1).reminders().size)
        assertEquals(1, event.copy(prayerReminders = false).reminders().size)
        assertEquals(event.startsAt, event.copy(eventReminderMinutes = 0).reminders().first().at)
    }

    @Test
    fun supportsAllNinePrayersAndOneDayOffsets() {
        val prayers = com.mina.agpeya.data.PrayerCatalog.canonicalPrayers.mapIndexed { index, prayer ->
            EventPrayer(prayer.key, index * 180)
        }
        val full = event.copy(prayers = prayers, eventReminderMinutes = 60).validate()
        assertEquals(10, full.reminders().size)
        assertEquals(event.startsAt + 1440 * 60_000, full.endsAt)
        PrayerEvent.REMINDER_OPTIONS.forEach { event.copy(eventReminderMinutes = it).validate() }
    }

    @Test
    fun rejectsMalformedEvents() {
        val invalid = listOf(
            event.copy(id = "short"),
            event.copy(hostId = ""),
            event.copy(title = " "),
            event.copy(title = "a".repeat(101)),
            event.copy(startsAt = 0),
            event.copy(startsAt = Long.MAX_VALUE),
            event.copy(prayers = emptyList()),
            event.copy(prayers = listOf(EventPrayer("unknown", 0))),
            event.copy(prayers = listOf(EventPrayer("Prime", 1))),
            event.copy(prayers = listOf(EventPrayer("Prime", 0), EventPrayer("Prime", 30))),
            event.copy(prayers = listOf(EventPrayer("Prime", 0), EventPrayer("Terce", -1))),
            event.copy(prayers = listOf(EventPrayer("Prime", 0), EventPrayer("Terce", 1441))),
            event.copy(prayers = listOf(EventPrayer("Prime", 0), EventPrayer("Terce", 30), EventPrayer("Sext", 20))),
            event.copy(eventReminderMinutes = -2),
            event.copy(eventReminderMinutes = 10),
        )
        invalid.forEach { bad ->
            assertThrows("Expected invalid event: $bad", IllegalArgumentException::class.java) { bad.validate() }
        }
    }

    @Test
    fun invitationsAreNormalizedButDoNotAcceptPartialCodesOrLinks() {
        assertEquals(event.id, PrayerEvent.invitationCode("  ${event.id.uppercase()}\n"))
        repeat(50) { assertEquals(32, PrayerEvent.invitationCode(PrayerEvent.newId()).length) }
        listOf("", "a".repeat(31), "z".repeat(32), "https://example.com/${event.id}").forEach {
            assertThrows(IllegalArgumentException::class.java) { PrayerEvent.invitationCode(it) }
        }
    }

    @Test
    fun localCachePreservesCancellationMutedRemindersAndSyncTime() {
        val events = listOf(
            JoinedEvent(event, false, 1_899_000_000_000),
            JoinedEvent(event.copy(id = "b".repeat(32), cancelled = true), true, 1_899_100_000_000),
        )
        assertEquals(events, EventCodec.decode(EventCodec.encode(events)))
        assertTrue(EventCodec.decode("[]").isEmpty())
    }

    @Test
    fun corruptOrDuplicateCacheIsRejectedInsteadOfSilentlyReset() {
        val joined = JoinedEvent(event, syncedAt = 123)
        assertThrows(IllegalArgumentException::class.java) {
            EventCodec.decode(EventCodec.encode(listOf(joined, joined)))
        }
        val encoded = org.json.JSONArray(EventCodec.encode(listOf(joined)))
        encoded.getJSONObject(0).put("prayers", org.json.JSONArray()
            .put(JSONObject().put("key", "Prime").put("offsetMinutes", 2000)))
        assertThrows(IllegalArgumentException::class.java) { EventCodec.decode(encoded.toString()) }
        assertThrows(org.json.JSONException::class.java) { EventCodec.decode("invalid") }
    }

    @Test
    fun cacheRejectsOffsetsThatWouldOverflowAnInteger() {
        val encoded = org.json.JSONArray(EventCodec.encode(listOf(JoinedEvent(event, syncedAt = 123))))
        encoded.getJSONObject(0).getJSONArray("prayers").getJSONObject(0)
            .put("offsetMinutes", 4_294_967_296L)
        assertThrows(IllegalArgumentException::class.java) { EventCodec.decode(encoded.toString()) }
        val reminder = org.json.JSONArray(EventCodec.encode(listOf(JoinedEvent(event, syncedAt = 123))))
        reminder.getJSONObject(0).put("eventReminderMinutes", 4_294_967_311L)
        assertThrows(IllegalArgumentException::class.java) { EventCodec.decode(reminder.toString()) }
    }

    @Test
    fun cloudMapRoundTripPreservesAllNinePrayersAndUsesChronologicalOrder() {
        val full = event.copy(prayers = com.mina.agpeya.data.PrayerCatalog.canonicalPrayers.mapIndexed { i, p ->
            EventPrayer(p.key, i * 180)
        })
        assertEquals(full, prayerEventFromCloudFields(full.id, full.toCloudFields()))
        val reordered = event.toCloudFields() + ("prayers" to linkedMapOf("Terce" to 30L, "Prime" to 0L))
        assertEquals(event, prayerEventFromCloudFields(event.id, reordered))
        val simultaneous = event.copy(prayers = event.prayers.map { it.copy(offsetMinutes = 0) })
        assertEquals(simultaneous, prayerEventFromCloudFields(event.id, simultaneous.toCloudFields()))
        assertEquals(
            event.copy(cancelled = true),
            prayerEventFromCloudFields(event.id, event.copy(cancelled = true).toCloudFields()),
        )
    }

    @Test
    fun cloudFieldsRejectInvalidOrMissingDataWithoutDroppingPrayers() {
        val fields = event.toCloudFields()
        val invalid = listOf(
            fields - "hostId",
            fields + ("prayers" to emptyMap<String, Long>()),
            fields + ("prayers" to mapOf("Unknown" to 0L)),
            fields + ("prayers" to mapOf("Prime" to 0L, "Terce" to 4_294_967_296L)),
            fields + ("prayers" to mapOf("Prime" to "0")),
            fields + ("eventReminderMinutes" to 4_294_967_311L),
            fields + ("prayerReminders" to "true"),
        )
        invalid.forEach { bad ->
            assertThrows(RuntimeException::class.java) { prayerEventFromCloudFields(event.id, bad) }
        }
    }
}
