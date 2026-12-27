package dev.kalugaman.grandtap.home

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import dev.kalugaman.grandtap.R
import dev.kalugaman.grandtap.config.LauncherConfig
import dev.kalugaman.grandtap.config.SIDE_TILE_COUNT
import dev.kalugaman.grandtap.config.TILE_COUNT
import dev.kalugaman.grandtap.config.Tile
import kotlin.math.abs
import kotlin.math.sign

/** How much of the width a finger has to cross. */
private const val TURN_SHARE = 1f / 6

/**
 * The three screens as they lie next to each other, with the places of their tiles in [LauncherConfig.allTiles], and the list of
 * all apps, which a tile opens.
 */
enum class HomePage(
    @param:StringRes val title: Int,
    val tiles: IntRange,
) {
    LEFT(R.string.left_screen, sideTilesFrom(TILE_COUNT)),
    MAIN(R.string.main_screen, 0 until TILE_COUNT),
    RIGHT(R.string.right_screen, sideTilesFrom(TILE_COUNT + SIDE_TILE_COUNT)),
    ALL_APPS(R.string.all_apps, IntRange.EMPTY),
    ;

    companion object {
        val withTiles = entries.filter { !it.tiles.isEmpty() }

        fun of(tile: Int) = entries.first { tile in it.tiles }
    }
}

private fun sideTilesFrom(first: Int) = first until first + SIDE_TILE_COUNT

/** Those that can be opened: a side screen without a tile would only be a place to get lost in. */
val LauncherConfig.sideScreens: List<HomePage>
    get() = listOf(HomePage.LEFT, HomePage.RIGHT).filter { side -> allTiles.slice(side.tiles).any { it != Tile.Empty } }

/** Where a swipe leads. On a side screen every one leads back: a lost user does not know which way that is. */
fun LauncherConfig.after(
    page: HomePage,
    swiped: HomePage,
): HomePage? = if (page == HomePage.MAIN) swiped.takeIf { it in sideScreens } else HomePage.MAIN

/** The side from which a finger pulls a screen in by moving this far to the right, or to the left when [x] is negative. */
fun pulledBy(x: Float): HomePage? =
    when {
        x < 0 -> HomePage.RIGHT
        x > 0 -> HomePage.LEFT
        else -> null
    }

/** The screen that a finger has pulled in by moving this [way], or null when that is no swipe. Speed says nothing: a tremble is quick. */
fun swipedTo(
    way: Offset,
    width: Int,
): HomePage? = if (abs(way.x) < width * TURN_SHARE || abs(way.x) <= abs(way.y)) null else pulledBy(way.x)

/**
 * How far the screen goes with a finger that has moved by [x]: not at all as far as a tap may slide, and then twice as fast as the
 * finger until it has caught up.
 */
fun shiftFor(
    x: Float,
    tapSlide: Float,
): Float = sign(x) * (2 * (abs(x) - tapSlide)).coerceIn(0f, abs(x))

/** The screen that the user has turned to. Kept only here: an activity that is created anew starts on the main one. */
class Pages(
    private val say: (HomePage) -> Unit,
) {
    var current by mutableStateOf(HomePage.MAIN)
        private set

    fun turnTo(page: HomePage) {
        if (page == current) return
        current = page
        say(page)
    }

    /** Back to the main screen without a word. True when it was another one. */
    fun leave(): Boolean {
        val left = current != HomePage.MAIN
        current = HomePage.MAIN
        return left
    }
}
