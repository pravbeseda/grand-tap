package dev.kalugaman.grandtap.home

import org.junit.Assert.assertEquals
import org.junit.Test

class TapFilterTest {
    @Test
    fun `repeated taps within one second act once`() {
        var now = 0L
        val acted = mutableListOf<Long>()
        val counted = mutableListOf<Long>()
        val filter = TapFilter { now }

        for (time in listOf(50L, 170, 900, 1_049, 1_050, 1_200)) {
            now = time
            if (filter.tap { acted += time }) counted += time
        }

        assertEquals(listOf(50L, 1_050L), acted)
        assertEquals(acted, counted)
    }

    @Test
    fun `a tap right after the screen appeared is ignored`() {
        var time = 5_000L
        var taps = 0
        val filter = TapFilter { time }

        filter.restart()
        for (moment in listOf(5_100L, 5_999L, 6_000L)) {
            time = moment
            filter.tap { taps++ }
        }

        assertEquals(1, taps)
    }
}
