package dev.kalugaman.grandtap.home

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/** A finger that slides no further to the side still taps. */
private val TapSlide = 40.dp

/**
 * Tells which screen a single finger has pulled in, once it lifts. It sees every finger before the tiles do, and takes it away
 * from them when one has slid too far for a tap. The stock pager is not used, because it turns at a short, quick slip and
 * loses a tap that slides a little.
 */
@Composable
fun Modifier.swipeable(onSwipe: (HomePage) -> Unit): Modifier {
    val currentOnSwipe by rememberUpdatedState(onSwipe)
    return pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val starts = mutableMapOf(down.id to down.position)
            // The thumb that holds the phone may rest on the glass all the time, so a finger that comes later can still tap.
            val slid = mutableSetOf<PointerId>()
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val ways = event.changes.map { it.position - starts.getOrPut(it.id) { it.position } }
                if (ways.any { abs(it.x) > TapSlide.toPx() }) event.changes.mapTo(slid) { it.id }
                // Not when the phone took the gesture for itself: the finger then lifts already consumed.
                val lifted = event.changes.all { it.changedToUp() }
                event.changes.filter { it.id in slid }.forEach { it.consume() }
                if (lifted && starts.size == 1) swipedTo(ways.single(), size.width)?.let(currentOnSwipe)
            } while (event.changes.any { it.pressed })
        }
    }
}
