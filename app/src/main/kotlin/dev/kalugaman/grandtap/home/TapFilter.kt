package dev.kalugaman.grandtap.home

import android.os.SystemClock

const val QUIET_MILLIS = 1_000L

/** Lets one tap through and ignores the others for a second: a trembling finger taps more than once. */
class TapFilter(
    private val now: () -> Long = SystemClock::uptimeMillis,
) {
    private var last: Long? = null

    /** Call when the screen appears: a tap that follows at once was meant for the screen before it. */
    fun restart() {
        last = now()
    }

    /** True when the tap counted. */
    fun tap(action: () -> Unit): Boolean {
        val time = now()
        if (last?.let { time - it < QUIET_MILLIS } == true) return false
        last = time
        action()
        return true
    }
}
