package dev.kalugaman.grandtap.home

import org.junit.Assert.assertEquals
import org.junit.Test

class StockLauncherTest {
    private var timesOpened = 0
    private var isInstalled = true
    private val launcher = StockLauncher(start = { isInstalled.also { if (it) timesOpened++ } })

    @Test
    fun `the Home button leads to the tiles unless the stock launcher was opened`() {
        launcher.onHomeButton()

        assertEquals(0, timesOpened)
    }

    @Test
    fun `the Home button leads to the stock launcher until somebody goes back to the tiles`() {
        assertEquals(true, launcher.open())
        launcher.onHomeButton()
        launcher.onHomeButton()
        assertEquals(3, timesOpened)

        launcher.close()
        launcher.onHomeButton()

        assertEquals(3, timesOpened)
    }

    @Test
    fun `can be opened again`() {
        launcher.open()
        launcher.close()

        launcher.open()
        launcher.onHomeButton()

        assertEquals(3, timesOpened)
    }

    @Test
    fun `without a stock launcher the tiles stay`() {
        isInstalled = false
        assertEquals(false, launcher.open())

        isInstalled = true
        launcher.onHomeButton()

        assertEquals(0, timesOpened)
    }

    /** The phones of the first users have another launcher for elderly people next to the one they came with. */
    @Test
    fun `takes the home screen that came with the phone, then any other, and never itself or the stopgap of Android`() {
        val homes =
            listOf(
                Offer("com.example.other", "Main", isSystem = false, priority = 0),
                Offer("dev.kalugaman.grandtap", "Main", isSystem = false, priority = 0),
                Offer("com.example.stopgap", "Main", isSystem = true, priority = -1000),
                Offer("com.example.stock", "Main", isSystem = true, priority = 0),
            )

        assertEquals(listOf("com.example.stock", "com.example.other"), homes.stockFirst("dev.kalugaman.grandtap").map { it.packageName })
    }
}
