package dev.kalugaman.grandtap.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class PageTest {
    @Test
    fun `back leads through the menu out of the settings`() {
        assertEquals(listOf(Page.TILE_APP, Page.TILE, Page.MENU), way(Page.TILE_APP))
        assertEquals(listOf(Page.ALL_APPS, Page.MENU), way(Page.ALL_APPS))
        assertEquals(listOf(Page.CHECKLIST, Page.MENU), way(Page.CHECKLIST))
        assertEquals(listOf(Page.GATE), way(Page.GATE))
    }

    private fun way(from: Page) = generateSequence(from) { it.back }.toList()
}
