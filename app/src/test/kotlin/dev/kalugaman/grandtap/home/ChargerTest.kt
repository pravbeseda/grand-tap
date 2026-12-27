package dev.kalugaman.grandtap.home

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class ChargerTest {
    private val off = Battery(percent = 80, charging = false)
    private val on = Battery(percent = 80, charging = true)

    @Test
    fun `tells when the charger is connected and disconnected`() {
        assertEquals(listOf(true, false), told(off, PAUSE, on, PAUSE, off))
    }

    @Test
    fun `does not tell how it was at the start`() {
        assertEquals(emptyList<Boolean>(), told(on))
        assertEquals(emptyList<Boolean>(), told(null, off))
    }

    @Test
    fun `a new level or an unknown battery is no change of the charger`() {
        assertEquals(emptyList<Boolean>(), told(on, PAUSE, on.copy(percent = 81), PAUSE, null, PAUSE, on))
    }

    @Test
    fun `a new level does not put off the news`() {
        assertEquals(listOf(true, false), told(off, on, SHORT, on.copy(percent = 81), SHORT, on.copy(percent = 82), SHORT, off))
    }

    @Test
    fun `a loose plug is told once it has settled`() {
        assertEquals(emptyList<Boolean>(), told(off, on, off))
        assertEquals(listOf(true), told(off, on, off, on))
    }

    /** What is told about [reports], in which a number is a pause in milliseconds. */
    private fun told(vararg reports: Any?): List<Boolean> {
        val told = mutableListOf<Boolean>()
        val battery = flow { for (report in reports) if (report is Long) delay(report) else emit(report as Battery?) }
        runBlocking { battery.onChargerChange(settleMillis = SETTLE) { told += it } }
        return told
    }

    private companion object {
        const val SETTLE = 200L
        const val SHORT = 100L
        const val PAUSE = 400L
    }
}
