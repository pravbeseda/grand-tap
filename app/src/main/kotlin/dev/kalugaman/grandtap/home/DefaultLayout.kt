package dev.kalugaman.grandtap.home

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import dev.kalugaman.grandtap.R
import dev.kalugaman.grandtap.config.LauncherConfig
import dev.kalugaman.grandtap.config.SIDE_TILE_COUNT
import dev.kalugaman.grandtap.config.Tile

/** What the first tiles open. Which app that is depends on the phone, and so does its icon: the tile shows [symbol] instead. */
enum class Purpose(
    @param:StringRes val label: Int,
    @param:DrawableRes val symbol: Int,
) {
    CALLS(R.string.calls, R.drawable.ic_calls),
    MESSAGES(R.string.messages, R.drawable.ic_messages),
    CAMERA(R.string.camera, R.drawable.ic_camera),
    MAGNIFIER(R.string.magnifier, R.drawable.ic_magnifier),
    GALLERY(R.string.gallery, R.drawable.ic_gallery),
}

/**
 * The icon that opens the app behind one of these answers. An app that came with the phone goes first, because the helper knows
 * it. Some phones keep the calls and the contacts in one package, with an icon for each; then it is the icon that answers itself.
 */
fun List<Offer>.iconAmong(icons: List<Offer>): Offer? =
    sortedByDescending { it.isSystem }.firstNotNullOfOrNull { answer ->
        val own = icons.filter { it.packageName == answer.packageName }
        own.find { icon -> any { it.packageName == icon.packageName && it.activityName == icon.activityName } } ?: own.firstOrNull()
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
            leftTiles = List(SIDE_TILE_COUNT) { Tile.Empty },
            rightTiles = List(SIDE_TILE_COUNT - 1) { Tile.Empty } + Tile.Settings(text(R.string.settings_tile)),
        )
    }
}
