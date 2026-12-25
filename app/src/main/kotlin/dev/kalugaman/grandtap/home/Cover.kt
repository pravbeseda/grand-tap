package dev.kalugaman.grandtap.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.kalugaman.grandtap.call.MissedCall
import dev.kalugaman.grandtap.config.Tile

private const val MESSAGE_MILLIS = 3_000L
private const val CHOICE_MILLIS = 60_000L

/** What stands in front of the tiles for a while. No data classes: a second call to the same person has a time of its own. */
sealed interface Cover {
    /** What is said when it appears; an empty phrase is silence. */
    val phrase: String
    val millis: Long
    val person: Tile.Person? get() = null

    /** A call that can still be taken back. The first second, in which touches are ignored, comes on top of [timeToCancel]. */
    class Countdown(
        override val person: Tile.Person,
        override val phrase: String,
        timeToCancel: Long,
    ) : Cover {
        override val millis = QUIET_MILLIS + timeToCancel
    }

    /** The phone needs a moment to show the call, and the tiles would look as if it had been cancelled. */
    class Placed(
        override val person: Tile.Person,
        override val phrase: String = "",
    ) : Cover {
        override val millis = MESSAGE_MILLIS
    }

    /** Who was missed and when, until the user calls back, closes it or walks away. */
    class Missed(
        val call: MissedCall,
        override val phrase: String,
        val day: String,
        val time: String,
    ) : Cover {
        override val millis = CHOICE_MILLIS
    }

    /** What went wrong with the last tap. */
    class Notice(
        override val phrase: String,
    ) : Cover {
        override val millis = MESSAGE_MILLIS
    }
}

/**
 * Shows one cover at a time, and places a call once, when nobody has cancelled it. Android itself lets a home screen call from
 * the background and from a locked phone, so [cancel] has to come as soon as the user cannot see the countdown any more.
 */
class Covers(
    private val taps: TapFilter,
    private val say: (String) -> Unit,
    private val isReadAloud: () -> Boolean,
    private val onCancel: () -> Unit,
    private val place: (Tile.Person) -> Cover,
) {
    /** Null when the tiles are in front. */
    var current by mutableStateOf<Cover?>(null)
        private set

    fun show(cover: Cover) {
        change(cover)
        say(cover.phrase)
    }

    /** A screen reader keeps the app itself silent, so it gets something to read. */
    fun tell(phrase: String) = if (isReadAloud()) show(Cover.Notice(phrase)) else say(phrase)

    /** Takes back a call, or leaves a missed one as it is; what has already happened goes away by itself. */
    fun cancel() {
        val left = current
        if (left !is Cover.Countdown && left !is Cover.Missed) return
        change(null)
        if (left is Cover.Countdown) onCancel() else say("")
    }

    /** Takes the cover whose time is up, because the timer of one that is already gone may still go off. */
    fun onTimeUp(ended: Cover) {
        if (current !== ended) return
        change(null)
        if (ended is Cover.Countdown) show(place(ended.person))
    }

    /** A finger may still be on its way to what was there before. */
    private fun change(next: Cover?) {
        current = next
        taps.restart()
    }
}
