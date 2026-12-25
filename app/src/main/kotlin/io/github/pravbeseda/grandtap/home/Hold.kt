package io.github.pravbeseda.grandtap.home

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics

const val HOLD_MILLIS = 5_000L

/** The stock long press is not used, because a firm press ends it early whatever its timeout is. */
@Composable
fun Modifier.holdable(
    label: String,
    onHold: () -> Unit,
): Modifier {
    val currentOnHold by rememberUpdatedState(onHold)
    return semantics(mergeDescendants = true) {
        onLongClick(label) {
            currentOnHold()
            true
        }
    }.pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown()
            val ended =
                withTimeoutOrNull(HOLD_MILLIS) {
                    waitForUpOrCancellation()
                    true
                }
            if (ended == null) currentOnHold()
        }
    }
}
