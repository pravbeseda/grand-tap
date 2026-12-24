package io.github.pravbeseda.grandtap.config

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

const val TILE_COUNT = 6

@Serializable
enum class ThemeChoice { BLACK, WHITE }

/** A person is a snapshot, so deleting or syncing contacts cannot break the tile. */
@Serializable
sealed interface Tile {
    @Serializable
    @SerialName("empty")
    data object Empty : Tile

    @Serializable
    @SerialName("person")
    data class Person(
        val label: String,
        val phoneNumber: String,
        val photoFile: String? = null,
    ) : Tile

    @Serializable
    @SerialName("app")
    data class App(
        val label: String,
        val packageName: String,
        val activityName: String,
    ) : Tile
}

@Serializable
data class LauncherConfig(
    val tiles: List<Tile> = List(TILE_COUNT) { Tile.Empty },
    val theme: ThemeChoice = ThemeChoice.BLACK,
    val setupDone: Boolean = false,
) {
    init {
        require(tiles.size == TILE_COUNT) { "Expected $TILE_COUNT tiles, got ${tiles.size}" }
    }
}
