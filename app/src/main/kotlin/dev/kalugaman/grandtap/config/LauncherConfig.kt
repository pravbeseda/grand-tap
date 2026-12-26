package dev.kalugaman.grandtap.config

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** On each of the three screens. */
const val TILE_COUNT = 6

@Serializable
enum class ThemeChoice { BLACK, WHITE }

/** A person is a snapshot, so deleting or syncing contacts cannot break the tile. */
@Serializable
sealed interface Tile {
    val label: String

    @Serializable
    @SerialName("empty")
    data object Empty : Tile {
        override val label get() = ""
    }

    @Serializable
    @SerialName("person")
    data class Person(
        override val label: String,
        val phoneNumber: String,
        val photoFile: String? = null,
    ) : Tile

    @Serializable
    @SerialName("app")
    data class App(
        override val label: String,
        val packageName: String,
        val activityName: String,
    ) : Tile

    /** Opens a large list of every app. */
    @Serializable
    @SerialName("allApps")
    data class AllApps(
        override val label: String,
    ) : Tile

    /** Opens the home screen that came with the phone. Which one that is, is looked up anew every time. */
    @Serializable
    @SerialName("stockLauncher")
    data class StockLauncher(
        override val label: String,
    ) : Tile

    /** Turns the light of the phone on and off. */
    @Serializable
    @SerialName("flashlight")
    data class Flashlight(
        override val label: String,
    ) : Tile

    /** Opens the settings without the digits. */
    @Serializable
    @SerialName("settings")
    data class Settings(
        override val label: String,
    ) : Tile
}

@Serializable
data class LauncherConfig(
    /** Of the main screen. The side screens have lists of their own, so that settings without them stay valid. */
    val tiles: List<Tile> = List(TILE_COUNT) { Tile.Empty },
    val leftTiles: List<Tile> = List(TILE_COUNT) { Tile.Empty },
    val rightTiles: List<Tile> = List(TILE_COUNT) { Tile.Empty },
    val theme: ThemeChoice = ThemeChoice.BLACK,
    val speechEnabled: Boolean = true,
    val setupDone: Boolean = false,
    /** When the missed calls came that the user has closed, in epoch millis. */
    val closedCalls: Set<Long> = emptySet(),
) {
    /** Every index of a tile counts through this list. */
    val allTiles get() = tiles + leftTiles + rightTiles

    init {
        for (screen in listOf(tiles, leftTiles, rightTiles)) {
            require(screen.size == TILE_COUNT) { "Expected $TILE_COUNT tiles, got ${screen.size}" }
        }
    }
}

fun LauncherConfig.withTile(
    index: Int,
    change: (Tile) -> Tile,
): LauncherConfig {
    val (main, left, right) = allTiles.mapIndexed { i, tile -> if (i == index) change(tile) else tile }.chunked(TILE_COUNT)
    return copy(tiles = main, leftTiles = left, rightTiles = right)
}

/** A blank label would leave a tile without a name, so it changes nothing. */
fun Tile.labelled(label: String): Tile =
    when {
        label.isBlank() -> this
        this is Tile.Person -> copy(label = label.trim())
        this is Tile.App -> copy(label = label.trim())
        this is Tile.AllApps -> copy(label = label.trim())
        this is Tile.StockLauncher -> copy(label = label.trim())
        this is Tile.Flashlight -> copy(label = label.trim())
        this is Tile.Settings -> copy(label = label.trim())
        else -> this
    }
