package io.github.pravbeseda.grandtap.home

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val LOW_BATTERY_PERCENT = 20

data class Battery(
    val percent: Int,
    val charging: Boolean,
)

data class HeaderState(
    val time: String,
    val weekday: String,
    val battery: Battery?,
) {
    val needsCharging: Boolean
        get() = battery != null && !battery.charging && battery.percent <= LOW_BATTERY_PERCENT
}

fun headerState(
    now: LocalDateTime,
    battery: Battery?,
    locale: Locale,
    is24Hour: Boolean,
) = HeaderState(
    time = now.format(DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm", locale)),
    weekday = now.format(DateTimeFormatter.ofPattern("cccc", locale)).replaceFirstChar { it.titlecase(locale) },
    battery = battery,
)

/** Takes the extras of `ACTION_BATTERY_CHANGED`; null when the phone reports no usable level. */
fun batteryOf(
    level: Int,
    scale: Int,
    plugged: Int,
): Battery? = if (level < 0 || scale <= 0) null else Battery(percent = level * 100 / scale, charging = plugged != 0)
