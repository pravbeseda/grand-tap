package dev.kalugaman.grandtap.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle

/** What only the phone knows, and may change while another screen is in front. */
@Composable
fun <T> readOnReturn(
    initial: T,
    key: Any? = Unit,
    read: suspend () -> T,
): State<T> {
    val lifecycle = LocalLifecycleOwner.current
    return produceState(initial, key, lifecycle) {
        // Not at the start of a screen: Android does not stop one that is left for only a second or two.
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { value = read() }
    }
}
