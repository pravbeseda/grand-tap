package dev.kalugaman.grandtap.config

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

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
}

@Serializable
data class LauncherConfig(
    val tiles: List<Tile> = List(TILE_COUNT) { Tile.Empty },
    val theme: ThemeChoice = ThemeChoice.BLACK,
    val speechEnabled: Boolean = true,
    val setupDone: Boolean = false,
    /** When the missed calls came that the user has closed, in epoch millis. */
    val closedCalls: Set<Long> = emptySet(),
) {
    init {
        require(tiles.size == TILE_COUNT) { "Expected $TILE_COUNT tiles, got ${tiles.size}" }
    }
}

fun LauncherConfig.withTile(
    index: Int,
    change: (Tile) -> Tile,
) = copy(tiles = tiles.mapIndexed { i, tile -> if (i == index) change(tile) else tile })

/** A blank label would leave a tile without a name, so it changes nothing. */
fun Tile.labelled(label: String): Tile =
    when {
        label.isBlank() -> this
        this is Tile.Person -> copy(label = label.trim())
        this is Tile.App -> copy(label = label.trim())
        else -> this
    }
