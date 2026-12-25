package dev.kalugaman.grandtap.home

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZonedDateTime
import java.util.Locale

class CallTimeTest {
    @Test
    fun `the day changes at midnight where the phone is`() {
        val now = "2026-12-25T00:10+04:00"

        assertEquals(CallTime(isToday = true, "00:00"), callTime("2026-12-25T00:00+04:00", now))
        assertEquals(CallTime(isToday = false, "23:59"), callTime("2026-12-24T23:59+04:00", now))
        assertEquals(CallTime(isToday = false, "00:10"), callTime("2026-12-24T00:10+04:00", now))
        // The same day in London, but already the next one here.
        assertEquals(CallTime(isToday = true, "00:05"), callTime("2026-12-24T20:05Z", now))
    }

    @Test
    fun `tells morning from evening`() {
        val now = "2026-12-25T18:00Z"

        assertEquals("2:05 PM", callTime("2026-12-25T14:05Z", now, is24Hour = false).time)
        assertEquals("12:07 AM", callTime("2026-12-25T00:07Z", now, is24Hour = false).time)
    }

    private fun callTime(
        came: String,
        now: String,
        is24Hour: Boolean = true,
    ) = callTime(ZonedDateTime.parse(came).toInstant().toEpochMilli(), ZonedDateTime.parse(now), Locale.ENGLISH, is24Hour)
}
