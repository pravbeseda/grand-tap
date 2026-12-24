package io.github.pravbeseda.grandtap.settings

import io.github.pravbeseda.grandtap.config.ConfigStore
import io.github.pravbeseda.grandtap.config.LauncherConfig
import io.github.pravbeseda.grandtap.config.Tile
import io.github.pravbeseda.grandtap.config.withTile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.yield
import java.io.IOException

/**
 * Saves the helper's changes one at a time and in the order they were made. A change is finished in [scope] even when the
 * screen that asked for it is gone, and no photo is cleaned up while another one is still being copied.
 */
class SettingsEditor(
    private val store: ConfigStore,
    private val photos: PhotoFiles,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {
    private val turn = Mutex()
    private val failed = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** One event for every change that was not saved; the old settings are still there. */
    val failures: Flow<Unit> = failed

    fun change(edit: (LauncherConfig) -> LauncherConfig) = enqueue { edit }

    /** Puts what [read] finds on the tile; null means there was nothing usable. */
    fun fill(
        index: Int,
        read: suspend () -> Tile?,
    ) = enqueue { read()?.let { tile -> { config -> config.withTile(index) { tile } } } }

    private fun enqueue(prepare: suspend () -> ((LauncherConfig) -> LauncherConfig)?) {
        // Undispatched, so that changes queue up in the order of the calls; then off the caller's thread, which draws the screen.
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            turn.withLock {
                yield()
                try {
                    val edit = prepare()
                    if (edit == null) failed.tryEmit(Unit) else photos.deleteUnused(store.update(edit))
                } catch (ignored: IOException) {
                    failed.tryEmit(Unit)
                }
            }
        }
    }
}
