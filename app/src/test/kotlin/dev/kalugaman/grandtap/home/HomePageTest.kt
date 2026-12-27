package dev.kalugaman.grandtap.home

import androidx.compose.ui.geometry.Offset
import dev.kalugaman.grandtap.config.LauncherConfig
import dev.kalugaman.grandtap.config.Tile
import dev.kalugaman.grandtap.config.withTile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomePageTest {
    private val anna = Tile.Person("Anna", "555 0100")
    private val onlyRight = LauncherConfig().withTile(21) { anna }

    @Test
    fun `the tiles of the main screen come first, then those of the left and of the right one`() {
        assertEquals(listOf(0..5, 6..13, 14..21), listOf(HomePage.MAIN, HomePage.LEFT, HomePage.RIGHT).map { it.tiles })
        assertEquals(listOf(HomePage.MAIN, HomePage.LEFT, HomePage.RIGHT), listOf(5, 13, 14).map(HomePage::of))
    }

    @Test
    fun `a side screen opens only with a tile of its own`() {
        assertEquals(emptyList<HomePage>(), LauncherConfig().withTile(0) { anna }.sideScreens)
        assertEquals(listOf(HomePage.RIGHT), onlyRight.sideScreens)
        assertEquals(listOf(HomePage.LEFT, HomePage.RIGHT), onlyRight.withTile(6) { anna }.sideScreens)

        assertEquals(HomePage.RIGHT, onlyRight.after(HomePage.MAIN, swiped = HomePage.RIGHT))
        assertNull(onlyRight.after(HomePage.MAIN, swiped = HomePage.LEFT))
    }

    @Test
    fun `every swipe on a side screen leads back`() {
        for (page in listOf(HomePage.LEFT, HomePage.RIGHT)) {
            for (swiped in listOf(HomePage.LEFT, HomePage.RIGHT)) assertEquals(HomePage.MAIN, onlyRight.after(page, swiped))
        }
    }

    @Test
    fun `the list of all apps has no tiles, and no swipe leads to it`() {
        assertEquals(emptyList<Int>(), HomePage.ALL_APPS.tiles.toList())
        assertEquals(listOf(HomePage.LEFT, HomePage.MAIN, HomePage.RIGHT), HomePage.withTiles)
        assertEquals(false, HomePage.ALL_APPS in onlyRight.sideScreens)
    }

    /** On a phone 360 wide, by the plan: a sixth of the width, and further sideways than up or down. */
    @Test
    fun `only a long movement to the side is a swipe, and it pulls the next screen in from the other side`() {
        val left = listOf(Offset(60f, 0f), Offset(200f, 199f))
        val right = listOf(Offset(-60f, 0f), Offset(-200f, 199f), Offset(-200f, -199f))
        val none = listOf(Offset.Zero, Offset(-59f, 0f), Offset(59f, 0f), Offset(200f, 200f), Offset(0f, 300f))

        val swiped = (left + right + none).groupBy { swipedTo(it, width = 360) }

        assertEquals(mapOf(HomePage.LEFT to left, HomePage.RIGHT to right, null to none), swiped)
    }

    /** By the plan: it stays while the finger may still tap, up to 40, and has caught up with it at 80. */
    @Test
    fun `the screen stays for a tap, and then catches up with the finger`() {
        val shifts = mapOf(0f to 0f, 38f to 0f, 40f to 0f, 50f to 20f, 60f to 40f, 80f to 80f, 150f to 150f)

        for ((finger, screen) in shifts) {
            assertEquals(screen, shiftFor(finger, tapSlide = 40f), 0f)
            assertEquals(-screen, shiftFor(-finger, tapSlide = 40f), 0f)
        }
    }

    @Test
    fun `says a screen only when it is another one`() {
        val said = mutableListOf<HomePage>()
        val pages = Pages { said += it }

        pages.turnTo(HomePage.MAIN)
        pages.turnTo(HomePage.LEFT)
        assertEquals(HomePage.LEFT, pages.current)
        pages.turnTo(HomePage.MAIN)

        assertEquals(HomePage.MAIN, pages.current)
        assertEquals(listOf(HomePage.LEFT, HomePage.MAIN), said)
    }

    @Test
    fun `leaves a side screen in silence, and knows whether there was one to leave`() {
        val said = mutableListOf<HomePage>()
        val pages = Pages { said += it }
        pages.turnTo(HomePage.LEFT)

        assertEquals(listOf(true, false), List(2) { pages.leave() })

        assertEquals(HomePage.MAIN, pages.current)
        assertEquals(listOf(HomePage.LEFT), said)
    }
}
