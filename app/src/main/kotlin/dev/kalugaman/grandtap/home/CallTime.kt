package dev.kalugaman.grandtap.home

import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** When a missed call came. It is shown for 24 hours, so that was today or yesterday. */
data class CallTime(
    val isToday: Boolean,
    val time: String,
)

/** Takes the [date] in epoch millis. Unlike the clock, a time that is gone needs "AM" or "PM". */
fun callTime(
    date: Long,
    now: ZonedDateTime,
    locale: Locale,
    is24Hour: Boolean,
): CallTime {
    val came = Instant.ofEpochMilli(date).atZone(now.zone)
    return CallTime(
        isToday = came.toLocalDate() == now.toLocalDate(),
        time = came.format(DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm a", locale)),
    )
}
