package dev.kalugaman.grandtap.home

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

/**
 * The stock long press is not used, because a firm press ends it early whatever its timeout is. Screen readers are offered only
 * the hold: the tap makes the app speak, which it leaves to them.
 */
@Composable
fun Modifier.holdable(
    label: String,
    onTap: () -> Unit,
    onHold: () -> Unit,
): Modifier {
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnHold by rememberUpdatedState(onHold)
    return semantics(mergeDescendants = true) {
        onLongClick(label) {
            currentOnHold()
            true
        }
    }.pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown()
            when (withTimeoutOrNull(HOLD_MILLIS) { waitForUpOrCancellation() != null }) {
                true -> currentOnTap()
                null -> currentOnHold()
                false -> Unit
            }
        }
    }
}
