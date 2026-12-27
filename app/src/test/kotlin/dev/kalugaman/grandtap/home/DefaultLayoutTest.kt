package dev.kalugaman.grandtap.home

import dev.kalugaman.grandtap.R
import dev.kalugaman.grandtap.config.LauncherConfig
import dev.kalugaman.grandtap.config.ThemeChoice
import dev.kalugaman.grandtap.config.Tile
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class DefaultLayoutTest {
    private val texts =
        mapOf(R.string.flashlight to "Light", R.string.regular to "Regular", R.string.apps to "Apps", R.string.settings_tile to "Settings")

    @Test
    fun `puts the tiles where the owner wants them`() {
        val filled = fill(LauncherConfig())

        assertEquals(
            listOf(
                app(Purpose.CALLS),
                app(Purpose.MESSAGES),
                app(Purpose.CAMERA),
                Tile.Flashlight("Light"),
                Tile.StockLauncher("Regular"),
                Tile.AllApps("Apps"),
            ),
            filled.tiles,
        )
        assertEquals(List(8) { Tile.Empty }, filled.leftTiles)
        assertEquals(List(7) { Tile.Empty } + Tile.Settings("Settings"), filled.rightTiles)
    }

    @Test
    fun `a phone without a light gets the magnifier, and without that the gallery`() {
        val magnifier = fill(LauncherConfig(), hasFlashlight = false)
        val gallery = fill(LauncherConfig(), hasFlashlight = false, missing = setOf(Purpose.MAGNIFIER))

        assertEquals(listOf(app(Purpose.MAGNIFIER), app(Purpose.GALLERY)), listOf(magnifier, gallery).map { it.tiles[3] })
    }

    @Test
    fun `the place of what the phone does not have stays empty`() {
        val filled = fill(LauncherConfig(), hasFlashlight = false, missing = Purpose.entries.toSet())

        assertEquals(List(4) { Tile.Empty } + Tile.StockLauncher("Regular") + Tile.AllApps("Apps"), filled.tiles)
    }

    @Test
    fun `replaces the tiles of all three screens and nothing else`() {
        val anna = Tile.Person("Anna", "555 0100")
        val people = List(8) { anna }
        val used =
            LauncherConfig(
                List(6) { anna },
                people,
                people,
                ThemeChoice.WHITE,
                speechEnabled = false,
                setupDone = true,
                closedCalls = setOf(1),
            )
        val new = fill(LauncherConfig())

        assertEquals(used.copy(tiles = new.tiles, leftTiles = new.leftTiles, rightTiles = new.rightTiles), fill(used))
    }

    @Test
    fun `where one package holds the calls and the contacts, the icon of the calls is taken`() {
        val icons = listOf(offer("com.example.phone", "Contacts"), offer("com.example.phone", "Calls"), offer("com.example.other", "Calls"))

        assertEquals(icons[1], listOf(offer("com.example.phone", "Number"), offer("com.example.phone", "Calls")).iconAmong(icons))
        assertEquals(icons[0], listOf(offer("com.example.phone", "Number")).iconAmong(icons))
    }

    @Test
    fun `an app that came with the phone goes first, and one without an icon is passed over`() {
        val hidden = offer("com.example.hidden", "Camera", isSystem = true)
        val later = offer("com.example.later", "Camera")
        val stock = offer("com.example.stock", "Camera", isSystem = true)

        assertEquals(stock, listOf(later, hidden, stock).iconAmong(listOf(later, stock)))
        assertEquals(later, listOf(later, hidden).iconAmong(listOf(later, stock)))
        assertEquals(null, listOf(hidden).iconAmong(listOf(later, stock)))
        assertEquals(null, emptyList<Offer>().iconAmong(listOf(later, stock)))
    }

    private fun offer(
        packageName: String,
        activityName: String,
        isSystem: Boolean = false,
    ) = Offer(packageName, activityName, isSystem, priority = 0)

    private fun fill(
        config: LauncherConfig,
        hasFlashlight: Boolean = true,
        missing: Set<Purpose> = emptySet(),
    ) = runBlocking {
        DefaultLayout(texts::getValue, { hasFlashlight }, { purpose -> app(purpose).takeIf { purpose !in missing } }).fill(config)
    }

    private fun app(purpose: Purpose) = Tile.App(purpose.name, "com.example.$purpose", "Main")
}
