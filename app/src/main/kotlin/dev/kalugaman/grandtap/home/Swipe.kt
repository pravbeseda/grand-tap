package dev.kalugaman.grandtap.home

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/** A finger that slides no further to the side still taps. */
private val TapSlide = 40.dp

/**
 * Tells how far a single finger takes the screen along, as a share of the width, and then once how that has ended: with the screen
 * that it has pulled in, as soon as it has gone far enough, or with null when it lifts before that. A turn does not wait for the
 * lift, because remote control may be late with it. It sees every finger before the tiles do, and takes it away from them when
 * one has slid too far for a tap. The stock pager is not used, because it turns at a short, quick slip and loses a tap that slides
 * a little.
 */
@Composable
fun Modifier.swipeable(
    onPull: (Float) -> Unit = {},
    onEnd: (HomePage?) -> Unit = {},
): Modifier {
    val currentOnPull by rememberUpdatedState(onPull)
    val currentOnEnd by rememberUpdatedState(onEnd)
    return pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val starts = mutableMapOf(down.id to down.position)
            // The thumb that holds the phone may rest on the glass all the time, so a finger that comes later can still tap.
            val slid = mutableSetOf<PointerId>()
            var swiped: HomePage? = null
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val ways = event.changes.map { it.position - starts.getOrPut(it.id) { it.position } }
                if (ways.any { abs(it.x) > TapSlide.toPx() }) event.changes.mapTo(slid) { it.id }
                event.changes.filter { it.id in slid }.forEach { it.consume() }
                if (slid.isNotEmpty() && swiped == null) {
                    val way = if (starts.size == 1) ways.single() else Offset.Zero
                    currentOnPull(shiftFor(way.x, TapSlide.toPx()) / size.width)
                    swiped = swipedTo(way, size.width)?.also(currentOnEnd)
                }
            } while (event.changes.any { it.pressed })
            if (swiped == null) currentOnEnd(null)
        }
    }
}
