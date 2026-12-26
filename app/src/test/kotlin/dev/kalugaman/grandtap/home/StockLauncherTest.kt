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
    private val log = mutableListOf<String>()
    private var isInstalled = true
    private var isInCall = false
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
            isInCall = { isInCall },
            start = { isInstalled.also { if (it) log += "stock" } },
            comeBack = { log += "tiles" },
            scope = CoroutineScope(atOnce),
        )

    @Test
    fun `the Home button leads to the tiles unless the stock launcher was opened`() {
        launcher.onHomeButton()

        assertEquals(emptyList<String>(), log)
    }

    @Test
    fun `the Home button leads to the stock launcher until the phone falls asleep`() {
        assertEquals(true, launcher.open())
        launcher.onHomeButton()
        launcher.onHomeButton()
        assertEquals(listOf("stock", "stock", "stock"), log)

        fallAsleep()
        launcher.onHomeButton()
        fallAsleep()

        assertEquals(listOf("stock", "stock", "stock", "tiles"), log)
    }

    @Test
    fun `the tiles do not cover a call, and come back at the next sleep`() {
        launcher.open()

        isInCall = true
        fallAsleep()
        assertEquals(listOf("stock"), log)

        isInCall = false
        fallAsleep()
        assertEquals(listOf("stock", "tiles"), log)
    }

    /** Some messengers never tell that the call is over. */
    @Test
    fun `after a sleep during a call the Home button leads to the tiles for good`() {
        launcher.open()
        isInCall = true
        fallAsleep()

        launcher.onHomeButton()
        isInCall = false
        fallAsleep()

        assertEquals(listOf("stock"), log)
    }

    @Test
    fun `whoever goes back to the tiles stays there`() {
        launcher.open()

        launcher.close()
        launcher.onHomeButton()
        fallAsleep()

        assertEquals(listOf("stock"), log)
    }

    @Test
    fun `can be opened again after a sleep`() {
        launcher.open()
        fallAsleep()

        launcher.open()
        launcher.onHomeButton()

        assertEquals(listOf("stock", "tiles", "stock", "stock"), log)
    }

    @Test
    fun `opened twice, it still comes back once`() {
        launcher.open()
        launcher.open()

        fallAsleep()

        assertEquals(listOf("stock", "stock", "tiles"), log)
    }

    @Test
    fun `without a stock launcher the tiles stay`() {
        isInstalled = false

        assertEquals(false, launcher.open())
        fallAsleep()

        assertEquals(emptyList<String>(), log)
    }

    /** The phones of the first users have another launcher for elderly people next to the one they came with. */
    @Test
    fun `takes the home screen that came with the phone, then any other, and never itself or the stopgap of Android`() {
        val homes =
            listOf(
                HomeApp("com.example.other", "Main", isSystem = false, priority = 0),
                HomeApp("dev.kalugaman.grandtap", "Main", isSystem = false, priority = 0),
                HomeApp("com.example.stopgap", "Main", isSystem = true, priority = -1000),
                HomeApp("com.example.stock", "Main", isSystem = true, priority = 0),
            )

        assertEquals(listOf("com.example.stock", "com.example.other"), homes.stockFirst("dev.kalugaman.grandtap").map { it.packageName })
    }

    private fun fallAsleep() = runBlocking { sleep.emit(Unit) }
}
