package dev.kalugaman.grandtap.home

import dev.kalugaman.grandtap.R
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.util.Locale

class AlarmTimeTest {
    @Test
    fun `an alarm within a day is shown without a day`() {
        assertEquals("23:05", alarmTime("2026-12-29T23:05").shown)
        assertEquals("7:30", alarmTime("2026-12-30T07:30").shown)
        assertEquals("21:40", alarmTime("2026-12-30T21:40").shown)
    }

    /** At six in the morning "7:00" would promise an alarm in an hour. */
    @Test
    fun `an alarm a day or more away is shown with its weekday`() {
        assertEquals("Ср 21:41", alarmTime("2026-12-30T21:41").shown)
        assertEquals("Пн 7:30", alarmTime("2027-01-04T07:30").shown)
        assertEquals("Вт 21:40", alarmTime("2027-01-05T21:40").shown)
    }

    @Test
    fun `an alarm a week or more away is shown with its date`() {
        assertEquals("5 янв. 21:41", alarmTime("2027-01-05T21:41").shown)
        assertEquals("20 янв. 7:30", alarmTime("2027-01-20T07:30").shown)
    }

    @Test
    fun `today and tomorrow change at midnight`() {
        assertEquals(R.string.alarm_today, alarmTime("2026-12-29T23:59").phrase)
        assertEquals(R.string.alarm_tomorrow, alarmTime("2026-12-30T00:00").phrase)
        assertEquals(R.string.alarm_tomorrow, alarmTime("2026-12-30T23:59").phrase)
        assertEquals(R.string.alarm_today, alarmTime("2026-12-30T07:30", now = "2026-12-30T00:10").phrase)
    }

    @Test
    fun `a later day is said with its weekday and date`() {
        val monday = alarmTime("2027-01-04T07:30")

        assertEquals(R.string.alarm_later, monday.phrase)
        assertEquals("7:30", monday.time)
        assertEquals("понедельник, 4 января", monday.day)
    }

    @Test
    fun `tells morning from evening`() {
        assertEquals("7:30 AM", alarmTime("2026-12-30T07:30", locale = Locale.US, is24Hour = false).shown)
        assertEquals("Mon 7:30 PM", alarmTime("2027-01-04T19:30", locale = Locale.US, is24Hour = false).shown)
    }

    private fun alarmTime(
        at: String,
        now: String = "2026-12-29T21:41",
        locale: Locale = Locale.forLanguageTag("ru"),
        is24Hour: Boolean = true,
    ) = alarmTime(LocalDateTime.parse(at), LocalDateTime.parse(now), locale, is24Hour)
}
