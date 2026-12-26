package dev.kalugaman.grandtap.home

import dev.kalugaman.grandtap.call.MissedCall
import dev.kalugaman.grandtap.config.Tile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CoversTest {
    private val anna = Tile.Person("Anna", "555 0100")
    private val boris = Tile.Person("Boris", "555 0101")

    private val missed = Cover.Missed(MissedCall(anna, 0), "Missed call: Anna", "Today", "14:35")

    private val leaving =
        Cover.Leaving(
            "Open the regular phone? To come back, turn the screen off.",
            listOf("Open the", "regular", "phone?"),
        )

    private var now = 0L
    private val taps = TapFilter { now }
    private val log = mutableListOf<String>()
    private var isReadAloud = false
    private var afterTheCall: Cover = Cover.Placed(anna)
    private val covers =
        Covers(
            taps = taps,
            say = { log += "say '$it'" },
            isReadAloud = { isReadAloud },
            onCancel = { log += "cancelled" },
            place = { person ->
                log += "call ${person.phoneNumber}"
                afterTheCall
            },
        )

    @Test
    fun `leaves a quiet second and then the time to cancel`() {
        assertEquals(4_000L, Cover.Countdown(anna, "Calling: Anna", timeToCancel = 3_000).millis)
    }

    @Test
    fun `calls once when the time is up, and in silence`() {
        val countdown = countDown(anna)
        assertEquals(listOf("say 'Calling: Anna'"), log)

        covers.onTimeUp(countdown)
        covers.onTimeUp(countdown)

        assertEquals(listOf("say 'Calling: Anna'", "call 555 0100", "say ''"), log)
    }

    @Test
    fun `a cancelled call is not placed`() {
        val countdown = countDown(anna)

        covers.cancel()
        covers.cancel()
        covers.onTimeUp(countdown)

        assertNull(covers.current)
        assertEquals(listOf("say 'Calling: Anna'", "cancelled"), log)
    }

    @Test
    fun `the timer of a cancelled call does not cut the next one short`() {
        val first = countDown(anna)
        covers.cancel()
        val second = countDown(boris)

        covers.onTimeUp(first)

        assertEquals(second, covers.current)
        assertEquals(emptyList<String>(), log.filter { it.startsWith("call") })
    }

    @Test
    fun `it is too late to cancel once the call is placed, and the name stays until the phone shows the call`() {
        covers.onTimeUp(countDown(anna))

        covers.cancel()

        assertEquals(afterTheCall, covers.current)
        assertEquals("say ''", log.last())
        assertEquals(3_000L, afterTheCall.millis)
        covers.onTimeUp(afterTheCall)
        assertNull(covers.current)
    }

    @Test
    fun `shows and says for three seconds what went wrong`() {
        afterTheCall = Cover.Notice("Cannot call")
        covers.onTimeUp(countDown(anna))

        covers.cancel()

        assertEquals(afterTheCall, covers.current)
        assertEquals("say 'Cannot call'", log.last())
        assertEquals(3_000L, afterTheCall.millis)
    }

    @Test
    fun `a tap meant for the countdown does not land on the tile that appears instead`() {
        countDown(anna)
        now += 5_000
        covers.cancel()

        now += 900
        taps.tap { log += "tile" }
        assertEquals("cancelled", log.last())

        now += 100
        taps.tap { log += "tile" }
        assertEquals("tile", log.last())
    }

    @Test
    fun `leaving a missed call is no cancelled call, and stops the voice`() {
        covers.show(missed)

        covers.cancel()

        assertNull(covers.current)
        assertEquals(listOf("say 'Missed call: Anna'", "say ''"), log)
    }

    @Test
    fun `leaving the question about the stock launcher stops the voice too`() {
        covers.show(leaving)

        covers.cancel()

        assertNull(covers.current)
        assertEquals(listOf("say 'Open the regular phone? To come back, turn the screen off.'", "say ''"), log)
    }

    @Test
    fun `nothing is opened when nobody answers for a minute`() {
        covers.show(leaving)

        covers.onTimeUp(leaving)

        assertNull(covers.current)
        assertEquals(60_000L, leaving.millis)
        assertEquals(1, log.size)
    }

    @Test
    fun `a missed call goes away by itself after a minute and calls nobody`() {
        covers.show(missed)

        covers.onTimeUp(missed)

        assertNull(covers.current)
        assertEquals(60_000L, missed.millis)
        assertEquals(listOf("say 'Missed call: Anna'"), log)
    }

    @Test
    fun `tells by voice, or on the screen where a screen reader keeps the app silent`() {
        covers.tell("Closed")
        assertNull(covers.current)

        isReadAloud = true
        covers.tell("Closed")

        assertEquals("Closed", covers.current?.phrase)
        assertEquals(listOf("say 'Closed'", "say 'Closed'"), log)
    }

    private fun countDown(person: Tile.Person) = Cover.Countdown(person, "Calling: ${person.label}", 3_000).also(covers::show)
}
