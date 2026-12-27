package dev.kalugaman.grandtap.home

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.coroutines.CoroutineContext

class StockLauncherTest {
    private val sleep = MutableSharedFlow<Unit>()
    private var timesOpened = 0
    private var isInstalled = true
    private val atOnce =
        object : CoroutineDispatcher() {
            override fun dispatch(
                context: CoroutineContext,
                block: Runnable,
            ) = block.run()
        }
    private val launcher =
        StockLauncher(
            sleep = sleep,
            start = { isInstalled.also { if (it) timesOpened++ } },
            scope = CoroutineScope(atOnce),
        )

    @Test
    fun `the Home button leads to the tiles unless the stock launcher was opened`() {
        launcher.onHomeButton()

        assertEquals(0, timesOpened)
    }

    @Test
    fun `the Home button leads to the stock launcher until the phone falls asleep`() {
        assertEquals(true, launcher.open())
        launcher.onHomeButton()
        launcher.onHomeButton()
        assertEquals(3, timesOpened)

        fallAsleep()
        launcher.onHomeButton()

        assertEquals(3, timesOpened)
    }

    @Test
    fun `whoever goes back to the tiles stays there`() {
        launcher.open()

        launcher.close()
        launcher.onHomeButton()

        assertEquals(1, timesOpened)
    }

    @Test
    fun `can be opened again after a sleep`() {
        launcher.open()
        fallAsleep()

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

    private fun fallAsleep() = runBlocking { sleep.emit(Unit) }
}
