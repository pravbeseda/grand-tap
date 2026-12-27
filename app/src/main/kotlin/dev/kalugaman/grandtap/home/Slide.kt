package dev.kalugaman.grandtap.home

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.flow.collectLatest

private const val SETTLE_MILLIS = 300

/** Two screens that move together: [from] was open, and [next] lies to the right of it when [side] is 1, or to the left when it is -1. */
data class Neighbours(
    val from: HomePage,
    val next: HomePage,
    val side: Int,
) {
    /** All movements are shares of the width. */
    var shift by mutableFloatStateOf(0f)

    operator fun contains(page: HomePage) = page == from || page == next

    fun placeOf(page: HomePage): Float = if (page == next) shift + side else shift
}

/** Moves the screens with the finger, so that a turn is seen before it happens, and then to their places. */
class Slide {
    /** Null while nothing moves. */
    var neighbours by mutableStateOf<Neighbours?>(null)
        private set
    private var isHeld by mutableStateOf(false)
    private var turnedTo: HomePage? = null

    /**
     * Puts the screens where the finger is. Never an animation: the next movement of the finger would end it before its first step.
     * [next] is null when there is no screen on that side: nothing may then look as if it would turn.
     */
    fun pull(
        from: HomePage,
        next: HomePage?,
        shift: Float,
    ) {
        isHeld = next != null
        if (next == null) return
        val pulled = Neighbours(from, next, side = if (shift < 0) 1 else -1)
        val moved = neighbours?.takeIf { it == pulled } ?: pulled
        moved.shift = shift
        neighbours = moved
    }

    /** [turnedTo] is null after a weak swipe, and after one that the phone has refused. */
    fun release(turnedTo: HomePage?) {
        this.turnedTo = turnedTo
        isHeld = false
    }

    /** Starts anew with every [page]. */
    suspend fun move(page: HomePage) {
        // Back, a screen reader or the sleep of the phone: only a turn by the finger is worth watching.
        if (page != turnedTo) neighbours = null
        turnedTo = null
        snapshotFlow { neighbours.takeUnless { isHeld } }.collectLatest { left ->
            if (left == null) return@collectLatest
            // A turn changes the page in this frame, which ends the movement of the old one before it shows that again.
            withFrameNanos {}
            val rest = if (page == left.next) -left.side.toFloat() else 0f
            animate(left.shift, rest, animationSpec = tween(SETTLE_MILLIS)) { shift, _ -> left.shift = shift }
            neighbours = null
        }
    }
}

@Composable
fun rememberSlide(page: HomePage): Slide {
    val slide = remember { Slide() }
    LaunchedEffect(page) { slide.move(page) }
    return slide
}
