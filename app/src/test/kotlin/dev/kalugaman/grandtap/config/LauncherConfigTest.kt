package dev.kalugaman.grandtap.config

import org.junit.Assert.assertEquals
import org.junit.Test

class LauncherConfigTest {
    @Test
    fun `changes one tile on any of the three screens`() {
        val anna = Tile.Person("Anna", "555 0100")

        for (index in 0..17) {
            val changed = LauncherConfig().withTile(index) { anna }

            assertEquals(List(18) { if (it == index) anna else Tile.Empty }, changed.tiles + changed.leftTiles + changed.rightTiles)
        }
    }

    @Test
    fun `a new label changes nothing else`() {
        assertEquals(Tile.Person("Mum", "555 0100", "photo-1.jpg"), Tile.Person("Anna", "555 0100", "photo-1.jpg").labelled(" Mum "))
        assertEquals(Tile.App("Music", "a.b", "a.b.C"), Tile.App("Radio", "a.b", "a.b.C").labelled("Music"))
        assertEquals(Tile.AllApps("Programs"), Tile.AllApps("Apps").labelled("Programs"))
        assertEquals(Tile.StockLauncher("For Boris"), Tile.StockLauncher("Regular phone").labelled("For Boris"))
        assertEquals(Tile.Flashlight("Light"), Tile.Flashlight("Flashlight").labelled("Light"))
        assertEquals(Tile.Settings("For Boris"), Tile.Settings("Settings").labelled("For Boris"))
        assertEquals(Tile.Empty, Tile.Empty.labelled("Anna"))
    }

    @Test
    fun `a tile is never left without a name`() {
        assertEquals(Tile.Person("Anna", "555 0100"), Tile.Person("Anna", "555 0100").labelled("  "))
    }
}
