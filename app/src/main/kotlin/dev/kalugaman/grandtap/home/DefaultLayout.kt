package dev.kalugaman.grandtap.home

import androidx.annotation.StringRes
import dev.kalugaman.grandtap.R
import dev.kalugaman.grandtap.config.LauncherConfig
import dev.kalugaman.grandtap.config.TILE_COUNT
import dev.kalugaman.grandtap.config.Tile

/** What the first tiles open. Which app that is depends on the phone. */
enum class Purpose(
    @param:StringRes val label: Int,
) {
    CALLS(R.string.calls),
    MESSAGES(R.string.messages),
    CAMERA(R.string.camera),
    MAGNIFIER(R.string.magnifier),
    GALLERY(R.string.gallery),
}

/** The tiles that a phone starts with, and those that the helper can go back to. */
class DefaultLayout(
    private val text: (Int) -> String,
    private val hasFlashlight: suspend () -> Boolean,
    private val find: suspend (Purpose) -> Tile.App?,
) {
    /** The place of an app that the phone does not have stays empty. */
    suspend fun fill(config: LauncherConfig): LauncherConfig {
        val light = if (hasFlashlight()) Tile.Flashlight(text(R.string.flashlight)) else find(Purpose.MAGNIFIER) ?: find(Purpose.GALLERY)
        val main =
            listOf(
                find(Purpose.CALLS),
                find(Purpose.MESSAGES),
                find(Purpose.CAMERA),
                light,
                Tile.StockLauncher(text(R.string.regular)),
                Tile.AllApps(text(R.string.apps)),
            )
        return config.copy(
            tiles = main.map { it ?: Tile.Empty },
            leftTiles = List(TILE_COUNT) { Tile.Empty },
            rightTiles = List(TILE_COUNT - 1) { Tile.Empty } + Tile.Settings(text(R.string.settings_tile)),
        )
    }
}
