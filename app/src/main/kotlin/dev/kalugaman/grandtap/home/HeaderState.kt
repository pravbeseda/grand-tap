package dev.kalugaman.grandtap.home

import androidx.annotation.StringRes
import dev.kalugaman.grandtap.R
import dev.kalugaman.grandtap.config.Tile
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val LOW_BATTERY_PERCENT = 20
private const val LARGE_LETTERS = 14

data class Battery(
    val percent: Int,
    val charging: Boolean,
) {
    /** Takes [percent]. */
    @get:StringRes
    val phrase get() = if (charging) R.string.battery_level_charging else R.string.battery_level
}

data class HeaderState(
    val time: String,
    /** Only said: the alarm has its place on the screen. */
    val weekday: String,
    val battery: Battery?,
    val missed: Tile.Person?,
    /** Null when none is set. */
    val alarm: AlarmTime? = null,
) {
    val needsCharging: Boolean
        get() = battery != null && !battery.charging && battery.percent <= LOW_BATTERY_PERCENT
}

fun headerState(
    now: LocalDateTime,
    battery: Battery?,
    locale: Locale,
    is24Hour: Boolean,
    missed: Tile.Person? = null,
) = HeaderState(
    time = now.format(DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm", locale)),
    weekday = now.format(DateTimeFormatter.ofPattern("cccc", locale)),
    battery = battery,
    missed = missed,
)

/** Takes the extras of `ACTION_BATTERY_CHANGED`; null when the phone reports no usable level. */
fun batteryOf(
    level: Int,
    scale: Int,
    plugged: Int,
): Battery? = if (level < 0 || scale <= 0) null else Battery(percent = level * 100 / scale, charging = plugged != 0)

/** The first words of a long name, which would become too small to read; a number stays whole. */
fun shortName(name: String): String =
    if (name.length <= LARGE_LETTERS || name.none(Char::isLetter)) {
        name
    } else {
        name.take(LARGE_LETTERS + 1).substringBeforeLast(' ', missingDelimiterValue = name.substringBefore(' '))
    }
