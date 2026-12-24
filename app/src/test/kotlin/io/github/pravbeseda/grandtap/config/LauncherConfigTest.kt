package io.github.pravbeseda.grandtap.config

import org.junit.Assert.assertEquals
import org.junit.Test

class LauncherConfigTest {
    @Test
    fun `a new label changes nothing else`() {
        assertEquals(Tile.Person("Mum", "555 0100", "photo-1.jpg"), Tile.Person("Anna", "555 0100", "photo-1.jpg").labelled(" Mum "))
        assertEquals(Tile.App("Music", "a.b", "a.b.C"), Tile.App("Radio", "a.b", "a.b.C").labelled("Music"))
        assertEquals(Tile.Empty, Tile.Empty.labelled("Anna"))
    }

    @Test
    fun `a tile is never left without a name`() {
        assertEquals(Tile.Person("Anna", "555 0100"), Tile.Person("Anna", "555 0100").labelled("  "))
    }
}
