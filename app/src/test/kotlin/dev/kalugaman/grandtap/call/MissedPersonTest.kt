package dev.kalugaman.grandtap.call

import android.provider.CallLog.Calls
import dev.kalugaman.grandtap.config.Tile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val DAY = 24 * 60L

class MissedPersonTest {
    private val anna = Tile.Person("Anna Smith", "555 0100")
    private val annaAtWork = Tile.Person("Anna Smith", "555 0102")
    private val boris = Tile.Person("Boris", "555 0101")
    private val otherAnna = Tile.Person("Anna Smith", "555 0103")

    /** By the number as the network reports it and as it is saved. */
    private val contacts =
        listOf("a" to anna, "a" to annaAtWork, "b" to boris, "c" to otherAnna)
            .map { (key, person) -> Contact(key, person) }
            .flatMap { listOf(it.person.phoneNumber to it, it.person.phoneNumber.replace(" ", "") to it) }
            .toMap()

    @Test
    fun `shows a missed call from the contacts`() {
        assertEquals(anna, missed(call("5550100", ago = 5)))
    }

    @Test
    fun `ignores strangers and hidden numbers, also when they called last`() {
        assertNull(missed(call("5550199", ago = 5), call("", ago = 6)))
        assertEquals(anna, missed(call("5550199", ago = 5), call("", ago = 6), call("5550100", ago = 7)))
    }

    @Test
    fun `disappears when the user calls back or answers later`() {
        for (type in listOf(Calls.OUTGOING_TYPE, Calls.INCOMING_TYPE, Calls.ANSWERED_EXTERNALLY_TYPE)) {
            assertNull("$type", missed(call("5550100", ago = 5), call("5550100", ago = 1, type)))
        }
    }

    @Test
    fun `disappears when the user calls another number of the same person`() {
        assertNull(missed(call("5550102", ago = 5), call("5550100", ago = 1, Calls.OUTGOING_TYPE)))
    }

    @Test
    fun `stays after an earlier call, a declined one and a call to somebody else of the same name`() {
        val others =
            arrayOf(
                call("5550100", ago = 9, Calls.INCOMING_TYPE),
                call("5550100", ago = 2, Calls.REJECTED_TYPE),
                call("5550103", ago = 1, Calls.OUTGOING_TYPE),
            )

        assertEquals(anna, missed(call("5550100", ago = 5), *others))
    }

    @Test
    fun `a declined call is not a missed one`() {
        assertNull(missed(call("5550100", ago = 5, Calls.REJECTED_TYPE)))
    }

    @Test
    fun `shows the most recent one, and then the one before it`() {
        val both = arrayOf(call("5550100", ago = 6), call("5550101", ago = 5))

        assertEquals(boris, missed(*both))
        assertEquals(anna, missed(*both, call("5550101", ago = 1, Calls.OUTGOING_TYPE)))
    }

    @Test
    fun `lasts for 24 hours`() {
        assertEquals(anna, missed(call("5550100", ago = DAY)))
        assertNull(missed(call("5550100", ago = DAY + 1)))
    }

    @Test
    fun `ignores calls from before the installation`() {
        assertEquals(anna, missed(call("5550100", ago = 5), installed = 5))
        assertNull(missed(call("5550100", ago = 5), installed = 4))
    }

    /** The clock was ahead and has been put right: calling back would look older than the call and never clear it. */
    @Test
    fun `ignores calls from the future`() {
        assertNull(missed(call("5550100", ago = -60), call("5550100", ago = 1, Calls.OUTGOING_TYPE)))
    }

    @Test
    fun `shows a person as on the tile`() {
        val tile = Tile.Person("Anya", "555 0100", "photo-1.jpg")

        assertEquals(tile, missed(call("5550100", ago = 5), tiles = listOf(boris, tile)))
        assertEquals(otherAnna, missed(call("5550103", ago = 5), tiles = listOf(tile)))
    }

    @Test
    fun `calls back the number that called, and not the one on the tile`() {
        val tile = Tile.Person("Anya", "555 0100", "photo-1.jpg")
        val tileOfWork = Tile.Person("Anya, work", "555 0102")

        assertEquals(tile.copy(phoneNumber = "555 0102"), missed(call("5550102", ago = 5), tiles = listOf(tile)))
        assertEquals(tileOfWork, missed(call("5550102", ago = 5), tiles = listOf(tile, tileOfWork)))
    }

    private fun call(
        number: String,
        ago: Long,
        type: Int = Calls.MISSED_TYPE,
    ) = LoggedCall(number, type, minutesAgo(ago))

    private fun missed(
        vararg calls: LoggedCall,
        tiles: List<Tile.Person> = emptyList(),
        installed: Long = 30 * DAY,
    ) = missedPerson(calls.toList(), tiles, minutesAgo(installed), minutesAgo(0)) { number ->
        // Android refuses to look for an empty number.
        require(number.isNotEmpty()) { "Nobody has an empty number" }
        contacts[number]
    }

    private fun minutesAgo(minutes: Long) = 1_800_000_000_000 - minutes * 60_000
}
