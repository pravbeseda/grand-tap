package dev.kalugaman.grandtap.config

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.encoding.Decoder

/** On the main screen. */
const val TILE_COUNT = 6

/** On a side screen, which has one more row in place of the clock. */
const val SIDE_TILE_COUNT = 8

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
    @Serializable(with = SideTiles::class)
    val leftTiles: List<Tile> = List(SIDE_TILE_COUNT) { Tile.Empty },
    @Serializable(with = SideTiles::class)
    val rightTiles: List<Tile> = List(SIDE_TILE_COUNT) { Tile.Empty },
    val theme: ThemeChoice = ThemeChoice.BLACK,
    val speechEnabled: Boolean = true,
    val setupDone: Boolean = false,
    /** When the missed calls came that the user has closed, in epoch millis. */
    val closedCalls: Set<Long> = emptySet(),
) {
    /** Every index of a tile counts through this list. */
    val allTiles get() = tiles + leftTiles + rightTiles

    init {
        for ((screen, count) in listOf(tiles to TILE_COUNT, leftTiles to SIDE_TILE_COUNT, rightTiles to SIDE_TILE_COUNT)) {
            require(screen.size == count) { "Expected $count tiles, got ${screen.size}" }
        }
    }
}

private val tileList = ListSerializer(Tile.serializer())

/** A side screen used to have a "Home" button in place of its first row. The tiles below it keep their places. */
private object SideTiles : KSerializer<List<Tile>> by tileList {
    override fun deserialize(decoder: Decoder): List<Tile> {
        val saved = tileList.deserialize(decoder)
        return if (saved.size == TILE_COUNT) List(SIDE_TILE_COUNT - TILE_COUNT) { Tile.Empty } + saved else saved
    }
}

fun LauncherConfig.withTile(
    index: Int,
    change: (Tile) -> Tile,
): LauncherConfig {
    val changed = allTiles.mapIndexed { i, tile -> if (i == index) change(tile) else tile }
    val (left, right) = changed.drop(TILE_COUNT).chunked(SIDE_TILE_COUNT)
    return copy(tiles = changed.take(TILE_COUNT), leftTiles = left, rightTiles = right)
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
