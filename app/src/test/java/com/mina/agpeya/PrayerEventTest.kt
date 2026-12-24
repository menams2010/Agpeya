package com.mina.agpeya

import com.mina.agpeya.events.EventCodec
import com.mina.agpeya.events.EventPrayer
import com.mina.agpeya.events.JoinedEvent
import com.mina.agpeya.events.PrayerEvent
import com.mina.agpeya.events.adding
import com.mina.agpeya.events.invitationCodeIn
import com.mina.agpeya.events.invitationLink
import com.mina.agpeya.events.liveAt
import com.mina.agpeya.events.nextAfter
import com.mina.agpeya.events.offsetUntil
import com.mina.agpeya.events.prayerAfter
import com.mina.agpeya.events.prayerAt
import com.mina.agpeya.events.progressAt
import com.mina.agpeya.events.removing
import com.mina.agpeya.events.shownOnHome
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
        val prayers = com.mina.agpeya.data.PrayerCatalog.gatheringPrayers.mapIndexed { index, prayer ->
            EventPrayer(prayer.key, index * 180)
        }
        val full = event.copy(prayers = prayers, eventReminderMinutes = 60).validate()
        assertEquals(10, full.reminders().size)
        assertEquals(event.startsAt + (1440 + 30) * 60_000L, full.endsAt)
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
    fun invitationsAreFoundInTheLinkTheCodeAndTheWholeMessage() {
        val code = "0123456789abcdef".repeat(2)
        val link = invitationLink("example.com", code)
        assertEquals("https://example.com/join#$code", link)
        listOf(code, " ${code.uppercase()}\n", link, "Vespers\nOpen:\n$link\n\nor paste the code:\n$code").forEach {
            assertEquals(code, invitationCodeIn(it))
        }
        listOf("", code.dropLast(1), code + "0", "https://example.com/join", "$code ${"a".repeat(32)}").forEach {
            assertThrows(IllegalArgumentException::class.java) { invitationCodeIn(it) }
        }
    }

    @Test
    fun progressFollowsEachPrayerToTheEndOfTheGathering() {
        val minute = 60_000L
        assertEquals(listOf(0f, 0f), event.progressAt(event.startsAt - minute))
        assertEquals(listOf(0.5f, 0f), event.progressAt(event.startsAt + 15 * minute))
        assertEquals(listOf(1f, 0.5f), event.progressAt(event.startsAt + 45 * minute))
        assertEquals(listOf(1f, 1f), event.progressAt(event.endsAt))
        val together = event.copy(prayers = event.prayers.map { it.copy(offsetMinutes = 0) })
        assertEquals(listOf(1f, 0f), together.progressAt(event.startsAt))
    }

    /** The website allows only this exact script, so a change to it must change firebase.json too. */
    @Test
    fun invitationPageScriptIsTheOneTheWebsiteAllows() {
        val root = generateSequence(java.io.File("").absoluteFile) { it.parentFile }.first { java.io.File(it, "firebase.json").isFile }
        val script = java.io.File(root, "hosting/join.html").readText().substringAfter("<script>").substringBefore("</script>")
        val hash = java.util.Base64.getEncoder().encodeToString(
            java.security.MessageDigest.getInstance("SHA-256").digest(script.toByteArray()),
        )
        assertTrue(java.io.File(root, "firebase.json").readText().contains("script-src 'sha256-$hash'"))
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
    fun hiddenGatheringStaysSavedButLeavesTheHomeScreen() {
        val shown = JoinedEvent(event, syncedAt = 1)
        val hidden = JoinedEvent(event.copy(id = "b".repeat(32)), syncedAt = 1, hidden = true)
        val events = EventCodec.decode(EventCodec.encode(listOf(shown, hidden)))
        assertEquals(listOf(shown, hidden), events)
        assertEquals(listOf(shown.event), events.shownOnHome())
        // Saved by a version that had no such option.
        val old = org.json.JSONArray(EventCodec.encode(listOf(hidden)))
        old.getJSONObject(0).remove("hidden")
        assertEquals(false, EventCodec.decode(old.toString()).single().hidden)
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
        val full = event.copy(prayers = com.mina.agpeya.data.PrayerCatalog.gatheringPrayers.mapIndexed { i, p ->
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

    @Test
    fun findsTheLiveGatheringAndTheNextOne() {
        val later = event.copy(id = "b".repeat(32), startsAt = event.startsAt + 86_400_000)
        val cancelled = event.copy(id = "c".repeat(32), startsAt = event.startsAt + 3_600_000, cancelled = true)
        val events = listOf(later, cancelled, event)
        assertNull(events.liveAt(event.startsAt - 1))
        assertEquals(event, events.nextAfter(event.startsAt - 1))
        assertEquals(event, events.liveAt(event.startsAt))
        assertEquals(later, events.nextAfter(event.startsAt))
        assertNull(events.liveAt(event.endsAt))
        assertNull(events.nextAfter(later.startsAt))
    }

    @Test
    fun aGatheringWithOnePrayerIsLiveUntilThatPrayerIsOver() {
        val single = event.copy(prayers = listOf(EventPrayer("Prime", 0))).validate()
        assertEquals(single, listOf(single).liveAt(single.startsAt))
        assertEquals(single, listOf(single).liveAt(single.startsAt + 29 * 60_000))
        assertNull(listOf(single).liveAt(single.startsAt + 30 * 60_000))
    }

    @Test
    fun knowsTheCurrentAndTheNextPrayer() {
        val terce = event.startsAt + 30 * 60_000
        assertEquals("Prime", event.prayerAt(event.startsAt).key)
        assertEquals("Terce", event.prayerAfter(event.startsAt)?.key)
        assertEquals("Terce", event.prayerAt(terce).key)
        assertNull(event.prayerAfter(terce))
    }

    @Test
    fun addedPrayersKeepAgpeyaOrderAndHalfAnHourBetweenThem() {
        val prayers = emptyList<EventPrayer>().adding("Vespers").adding("Compline").adding("Prime").adding("Prime")
        assertEquals(listOf(EventPrayer("Prime", 0), EventPrayer("Vespers", 30), EventPrayer("Compline", 60)), prayers)
        event.copy(prayers = prayers).validate()
        val far = listOf(EventPrayer("Prime", 0), EventPrayer("Vespers", 600)).adding("Terce")
        assertEquals(listOf(0, 30, 600), far.map { it.offsetMinutes })
        val full = com.mina.agpeya.data.PrayerCatalog.gatheringPrayers.map { it.key }.shuffled(java.util.Random(1))
            .fold(emptyList<EventPrayer>()) { list, key -> list.adding(key) }
        event.copy(prayers = full).validate()
        event.copy(prayers = listOf(EventPrayer("Prime", 0), EventPrayer("Terce", 1440)).adding("Sext")).validate()
    }

    @Test
    fun removingTheFirstPrayerKeepsTheOthersAtTheirTimes() {
        val prayers = listOf(EventPrayer("Prime", 0), EventPrayer("Terce", 30), EventPrayer("Sext", 90))
        assertEquals(listOf(EventPrayer("Terce", 0), EventPrayer("Sext", 60)) to 30, prayers.removing("Prime"))
        assertEquals(listOf(EventPrayer("Prime", 0), EventPrayer("Sext", 90)) to 0, prayers.removing("Terce"))
        assertEquals(emptyList<EventPrayer>() to 0, listOf(EventPrayer("Prime", 0)).removing("Prime"))
    }

    @Test
    fun aPrayerTimeBeforeTheStartMeansTheNextDay() {
        val start = java.util.Calendar.getInstance().apply {
            clear()
            set(2026, java.util.Calendar.JANUARY, 14, 23, 0)
        }.timeInMillis
        assertEquals(0, offsetUntil(start, 23, 0))
        assertEquals(30, offsetUntil(start, 23, 30))
        assertEquals(60, offsetUntil(start, 0, 0))
        assertEquals(1439, offsetUntil(start, 22, 59))
    }
}
