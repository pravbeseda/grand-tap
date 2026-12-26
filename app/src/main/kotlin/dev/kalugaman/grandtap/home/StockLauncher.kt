package dev.kalugaman.grandtap.home

import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/**
 * The home screen that came with the phone, for somebody who helps the user and is slowed down by huge tiles. Once it is open,
 * the Home button leads there too, until the screen goes off. Kept only in memory: after a crash the user finds the tiles.
 */
class StockLauncher(
    private val sleep: Flow<Unit>,
    private val isInCall: () -> Boolean,
    private val start: () -> Boolean,
    private val comeBack: () -> Unit,
    private val scope: CoroutineScope = MainScope(),
) {
    private var isOpen = false
    private var waiting: Job? = null

    /** False when the phone has none. */
    fun open(): Boolean {
        close()
        if (!start()) return false
        isOpen = true
        waiting =
            scope.launch {
                // The user would not find a call again behind the tiles. The Home button leads to them even so, because some
                // messengers never tell that a call is over.
                sleep.onEach { isOpen = false }.first { !isInCall() }
                comeBack()
            }
        return true
    }

    /** Whoever does not come by the Home button, but by the icon of this app, wants the tiles back. */
    fun follow(intent: Intent) = if (intent.hasCategory(Intent.CATEGORY_HOME)) onHomeButton() else close()

    fun onHomeButton() {
        if (isOpen) start() else close()
    }

    fun close() {
        isOpen = false
        waiting?.cancel()
    }
}

/** An activity of another app that Android names when it is asked for one. */
class Offer(
    val packageName: String,
    val activityName: String,
    val isSystem: Boolean,
    val priority: Int,
)

/** Whoever helps will know the one that came with the phone. A negative priority marks the empty stopgap of Android. */
fun List<Offer>.stockFirst(ownPackage: String): List<Offer> =
    filter { it.packageName != ownPackage && it.priority >= 0 }.sortedByDescending { it.isSystem }
