package com.mina.agpeya

import com.mina.agpeya.events.EventLimits
import com.mina.agpeya.events.EventUsage
import com.mina.agpeya.events.EventUsagePolicy as Policy
import com.mina.agpeya.events.httpsOrigin
import org.junit.Assert.*
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

class EventUsageGuardTest {
    private fun time(utc: String): Long = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).run {
        timeZone = TimeZone.getTimeZone("UTC")
        parse(utc)!!.time
    }

    private val now = time("2026-12-02 12:00")
    private fun initial() = Policy.current(EventUsage(), now)

    @Test
    fun allowsExactlyTwoHundredReservedReadsPerDay() {
        var usage = initial()
        repeat(200) { usage = Policy.reserve(usage, now, 1, 0) }
        assertEquals(200, usage.reads)
        assertEquals(0, usage.writes)
        val full = usage
        assertThrows(IllegalStateException::class.java) { Policy.reserve(full, now, 1, 0) }
    }

    @Test
    fun localDailyWriteLimitAllowsExactlyTwentyEventRequests() {
        var usage = initial()
        repeat(20) { usage = Policy.reserve(usage, now, 0, 1) }
        assertEquals(20, usage.writes)
        val full = usage
        assertThrows(IllegalStateException::class.java) { Policy.reserve(full, now, 0, 1) }
        assertEquals(1, Policy.reserve(full, now, 1, 0).reads)
    }

    @Test
    fun failedAttemptsRemainReservedAndCannotPartiallyOverrunBudget() {
        val reserved = Policy.reserve(initial(), now, 199, 19)
        // Reservations are persisted before I/O, regardless of its eventual outcome.
        assertThrows(IllegalStateException::class.java) { Policy.reserve(reserved, now, 3, 3) }
        assertEquals(199, reserved.reads)
        assertEquals(19, reserved.writes)
        val full = Policy.reserve(reserved, now, 1, 1)
        assertEquals(200, full.reads)
        assertEquals(20, full.writes)
    }

    @Test
    fun resetUsesPacificMidnightNotDeviceOrUtcMidnight() {
        val before = time("2026-12-03 07:59")
        val reset = time("2026-12-03 08:00")
        val full = Policy.reserve(initial(), now, 200, 20)
        assertThrows(IllegalStateException::class.java) { Policy.reserve(full, before, 1, 0) }
        val renewed = Policy.reserve(full, reset, 1, 0)
        assertEquals(1, renewed.reads)
        assertEquals(0, renewed.writes)
        assertTrue(renewed.day > full.day)
    }

    @Test
    fun pacificResetTracksDaylightSavingAndYearRollover() {
        assertEquals(Policy.dayAt(time("2026-07-02 07:00")), Policy.dayAt(time("2026-07-03 06:59")))
        assertTrue(Policy.dayAt(time("2026-07-03 07:00")) > Policy.dayAt(time("2026-07-03 06:59")))
        assertTrue(Policy.dayAt(time("2027-01-01 08:00")) > Policy.dayAt(time("2027-01-01 07:59")))
    }

    @Test
    fun clockRollbackDoesNotResetUsageOrBypassRefreshCooldown() {
        val usage = Policy.reserve(initial(), now, 200, 20).copy(lastRefresh = now)
        val yesterday = now - 86_400_000L
        assertEquals(usage, Policy.current(usage, yesterday))
        assertThrows(IllegalStateException::class.java) { Policy.reserve(usage, yesterday, 1, 0) }
        assertFalse(Policy.refreshAllowed(usage, yesterday, manual = true))
    }

    @Test
    fun refreshCooldownAppliesToManualRequestsAndSurvivesDailyReset() {
        assertTrue(Policy.refreshAllowed(initial(), now, manual = false))
        val attempted = initial().copy(lastRefresh = now)
        assertFalse(Policy.refreshAllowed(attempted, now + 59_999, manual = true))
        assertTrue(Policy.refreshAllowed(attempted, now + 60_000, manual = true))
        assertFalse(Policy.refreshAllowed(attempted, now + 899_999, manual = false))
        assertTrue(Policy.refreshAllowed(attempted, now + 900_000, manual = false))
        val beforeMidnight = time("2026-12-03 07:59")
        val acrossMidnight = Policy.current(attempted.copy(lastRefresh = beforeMidnight), beforeMidnight + 60_000)
        assertFalse(Policy.refreshAllowed(acrossMidnight, beforeMidnight + 60_000, manual = false))
    }

    @Test
    fun sharedQuotaBlockExpiresAtUtcMidnightWithoutExtendingToPacificMidnight() {
        val now = time("2026-12-02 23:59")
        val utcMidnight = time("2026-12-03 00:00")
        val blocked = Policy.current(EventUsage(blockedUntilUtc = utcMidnight), now)
        assertThrows(IllegalStateException::class.java) { Policy.reserve(blocked, now, 1, 0) }
        assertThrows(IllegalStateException::class.java) { Policy.reserve(blocked, now, 0, 1) }
        val renewed = Policy.reserve(blocked, utcMidnight, 1, 0)
        assertEquals(1, renewed.reads)
    }

    @Test
    fun negativeAndOversizedReservationsAreRejected() {
        listOf(-1 to 0, 0 to -1, 201 to 0, 0 to 21).forEach { (reads, writes) ->
            assertThrows(IllegalArgumentException::class.java) {
                Policy.reserve(initial(), now, reads, writes)
            }
        }
    }

    @Test
    fun remoteLimitsReplaceDefaults() {
        val limits = EventLimits.of(5, 2, 30, 120)
        var usage = initial()
        repeat(5) { usage = Policy.reserve(usage, now, 1, 0, limits) }
        val full = usage
        assertThrows(IllegalStateException::class.java) { Policy.reserve(full, now, 1, 0, limits) }
        val attempted = initial().copy(lastRefresh = now)
        assertFalse(Policy.refreshAllowed(attempted, now + 119_999, manual = true, limits = limits))
        assertTrue(Policy.refreshAllowed(attempted, now + 120_000, manual = true, limits = limits))
        assertFalse(Policy.refreshAllowed(attempted, now + 1_799_999, manual = false, limits = limits))
        assertTrue(Policy.refreshAllowed(attempted, now + 1_800_000, manual = false, limits = limits))
    }

    @Test
    fun remoteLimitsAreClampedToSafeRanges() {
        assertEquals(EventLimits(1, 1, 5, 30), EventLimits.of(0, -4, 1, 0))
        assertEquals(EventLimits(1_000, 100, 1_440, 3_600), EventLimits.of(99_999, 99_999, 99_999, 99_999))
        assertEquals(EventLimits(), EventLimits.of(200, 20, 15, 60))
    }

    @Test
    fun backendOriginAcceptsOnlyBareHttpsOrigins() {
        assertEquals("https://a.workers.dev", httpsOrigin("https://a.workers.dev/"))
        assertEquals("https://a.example.com:8443", httpsOrigin(" https://a.example.com:8443 "))
        listOf(
            null, "", "http://a.workers.dev", "https://a.workers.dev/v1", "https://u@a.workers.dev",
            "https://a.workers.dev?x=1", "https://a.workers.dev#x", "https:///path", "not a url",
        ).forEach { assertNull(it, httpsOrigin(it)) }
    }
}
