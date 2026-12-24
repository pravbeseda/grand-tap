package io.github.pravbeseda.grandtap.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsGateTest {
    @Test
    fun `opens after the three digits on the screen`() {
        val typed = listOf("", "4", "47", "471")

        assertEquals(
            listOf(GateState.WAITING, GateState.WAITING, GateState.WAITING, GateState.OPEN),
            typed.map { gateState("471", it) },
        )
    }

    @Test
    fun `closes at the first wrong digit`() {
        for (typed in listOf("7", "41", "472")) assertEquals(typed, GateState.CLOSED, gateState("471", typed))
    }

    @Test
    fun `asks for three different digits, not the same ones every time`() {
        val codes = List(200) { newCode() }

        assertTrue("$codes", codes.all { code -> code.length == 3 && code.all(Char::isDigit) && code.toSet().size == 3 })
        assertTrue("$codes", codes.distinct().size > 1)
    }
}
