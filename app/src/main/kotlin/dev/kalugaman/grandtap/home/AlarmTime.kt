package dev.kalugaman.grandtap.home

import androidx.annotation.StringRes
import dev.kalugaman.grandtap.R
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** When the next alarm rings. */
data class AlarmTime(
    /** With the day only when the alarm is a day or more away: without it the letters are the largest. */
    val shown: String,
    /** Takes [time] and [day]. */
    @get:StringRes val phrase: Int,
    val time: String,
    val day: String,
)

/** Unlike the clock, a time that is yet to come needs "AM" or "PM". */
fun alarmTime(
    at: LocalDateTime,
    now: LocalDateTime,
    locale: Locale,
    is24Hour: Boolean,
): AlarmTime {
    fun written(pattern: String) = at.format(DateTimeFormatter.ofPattern(pattern, locale)).replaceFirstChar { it.titlecase(locale) }
    val time = written(if (is24Hour) "H:mm" else "h:mm a")
    return AlarmTime(
        shown =
            when {
                at < now.plusDays(1) -> time
                at < now.plusWeeks(1) -> "${written("ccc")} $time"
                else -> "${written("d MMM")} $time"
            },
        phrase =
            when (at.toLocalDate()) {
                now.toLocalDate() -> R.string.alarm_today
                now.toLocalDate().plusDays(1) -> R.string.alarm_tomorrow
                else -> R.string.alarm_later
            },
        time = time,
        day = at.format(DateTimeFormatter.ofPattern("cccc, d MMMM", locale)),
    )
}
