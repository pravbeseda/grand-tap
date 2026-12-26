package dev.kalugaman.grandtap.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.collectLatest

private const val SETTLE_MILLIS = 300

/** Two screens that move together: [from] was open, and [next] lies to the right of it when [side] is 1, or to the left when it is -1. */
data class Neighbours(
    val from: HomePage,
    val next: HomePage,
    val side: Int,
) {
    /** All movements are shares of the width. */
    val shift = Animatable(0f)

    operator fun contains(page: HomePage) = page == from || page == next

    fun placeOf(page: HomePage): Float = if (page == next) shift.value + side else shift.value
}

/** Moves the screens with the finger, so that a turn is seen before it happens, and to their places once it has lifted. */
class Slide {
    /** Null while nothing moves. */
    var neighbours by mutableStateOf<Neighbours?>(null)
        private set
    private var finger by mutableStateOf<Float?>(null)
    private var turnedTo: HomePage? = null

    /** [next] is null when there is no screen on that side: nothing may then look as if it would turn. */
    fun pull(
        from: HomePage,
        next: HomePage?,
        way: Float,
    ) {
        if (next != null) {
            val pulled = Neighbours(from, next, side = if (way < 0) 1 else -1)
            if (pulled != neighbours) neighbours = pulled
        }
        finger = way.takeIf { next != null }
    }

    /** [turnedTo] is null after a weak swipe, and after one that the phone has refused. */
    fun release(turnedTo: HomePage?) {
        this.turnedTo = turnedTo
        finger = null
    }

    /** Starts anew with every [page]. */
    suspend fun move(page: HomePage) {
        // Back, "Home" or the sleep of the phone: only a turn by the finger is worth watching.
        if (page != turnedTo) neighbours = null
        turnedTo = null
        // Both, because a quick finger is gone again before anybody looks.
        snapshotFlow { finger to neighbours }.collectLatest { (way, moved) ->
            if (moved == null) return@collectLatest
            if (way != null) {
                // The screen starts late, when a tap is out of the question, and then has to catch up with the finger.
                moved.shift.animateTo(way, spring(stiffness = Spring.StiffnessHigh))
            } else {
                moved.shift.animateTo(if (page == moved.next) -moved.side.toFloat() else 0f, tween(SETTLE_MILLIS))
                neighbours = null
            }
        }
    }
}

@Composable
fun rememberSlide(page: HomePage): Slide {
    val slide = remember { Slide() }
    LaunchedEffect(page) { slide.move(page) }
    return slide
}
