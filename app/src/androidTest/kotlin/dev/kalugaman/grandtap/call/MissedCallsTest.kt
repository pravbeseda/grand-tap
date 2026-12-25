package dev.kalugaman.grandtap.call

import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.CallLog
import android.provider.CallLog.Calls
import android.provider.ContactsContract
import android.provider.ContactsContract.PhoneLookup
import android.provider.Settings
import android.test.mock.MockContentProvider
import android.test.mock.MockContentResolver
import androidx.core.net.toUri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.kalugaman.grandtap.config.LauncherConfig
import dev.kalugaman.grandtap.config.Tile
import dev.kalugaman.grandtap.config.withTile
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Nothing here comes from the phone: neither the calls nor the contacts. */
@RunWith(AndroidJUnit4::class)
class MissedCallsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val calls = FakeProvider()
    private val contacts = FakeProvider()
    private val phone =
        MockContentResolver(context).apply {
            addProvider(CallLog.AUTHORITY, calls)
            addProvider(ContactsContract.AUTHORITY, contacts)
        }
    private val anna = Tile.Person("Anna Smith", "8 555 010 0100")

    init {
        calls.rows = { listOf(call(null), call("+75550100100")) }
        contacts.rows =
            { uri -> if (uri.lastPathSegment in listOf("+75550100100", anna.phoneNumber)) listOf(contact(anna.label)) else emptyList() }
    }

    @Test
    fun takesTheNameAndTheNumberFromTheContacts() {
        assertEquals(anna, person())

        contacts.rows = { listOf(contact(name = null)) }
        assertEquals(Tile.Person(anna.phoneNumber, anna.phoneNumber), person())
    }

    @Test
    fun ignoresCallsFromBeforeTheInstallation() {
        assertEquals(null, person(installed = System.currentTimeMillis()))
    }

    @Test
    fun showsNothingWithoutAccessToTheCallsOrTheContacts() {
        assertEquals(null, person(changes = context.contentResolver.changes("content://no.such.provider/calls".toUri())))

        contacts.rows = { throw SecurityException("denied") }
        assertEquals(null, person())

        calls.rows = { throw SecurityException("denied") }
        assertEquals(null, person())
    }

    /** The helper has allowed it, but came back too quickly for Android to start the home screen anew. */
    @Test
    fun triesAgainEveryMinute() {
        val allowed = calls.rows
        calls.rows = { throw SecurityException("denied") }
        val minutes =
            flow {
                while (true) {
                    emit(Unit)
                    delay(50)
                }
            }

        val seen =
            runBlocking {
                withTimeout(TIMEOUT) {
                    MissedCalls(phone, 0, flowOf(LauncherConfig()), minutes, flowOf(Unit))
                        .call
                        .map { it?.person }
                        .distinctUntilChanged()
                        .onEach { calls.rows = allowed }
                        .take(2)
                        .toList()
                }
            }

        assertEquals(listOf(null, anna), seen)
    }

    @Test
    fun followsTheCallLogTheClockAndTheTiles() {
        val tile = Tile.Person("Anya", anna.phoneNumber, "photo-1.jpg")
        val config = MutableStateFlow(LauncherConfig())
        val minutes = MutableStateFlow(0)
        val changes = MutableStateFlow(0)
        val steps =
            listOf(
                {
                    calls.rows = { emptyList() }
                    changes.value++
                },
                {
                    calls.rows = { listOf(call("+75550100100")) }
                    minutes.value++
                },
                { config.value = LauncherConfig().withTile(3) { tile } },
                {},
            ).iterator()

        val seen =
            runBlocking {
                withTimeout(TIMEOUT) {
                    MissedCalls(phone, 0, config, minutes, changes.map {})
                        .call
                        .map { it?.person }
                        .distinctUntilChanged()
                        .onEach { steps.next()() }
                        .take(4)
                        .toList()
                }
            }

        assertEquals(listOf(anna, null, anna, tile), seen)
    }

    /** On an address that every app may watch and report. */
    @Test
    fun noticesEveryChange() {
        val address = Settings.System.getUriFor("grand_tap_test")
        val resolver = context.contentResolver

        val seen =
            runBlocking {
                withTimeout(TIMEOUT) {
                    resolver
                        .changes(address)
                        .onEach { resolver.notifyChange(address, null) }
                        .take(3)
                        .toList()
                }
            }

        assertEquals(3, seen.size)
    }

    private fun person(
        installed: Long = 0,
        changes: Flow<Unit> = flowOf(Unit),
    ) = first(missedCalls(installed, changes).call.map { it?.person })

    private fun missedCalls(
        installed: Long = 0,
        changes: Flow<Unit> = flowOf(Unit),
    ) = MissedCalls(phone, installed, flowOf(LauncherConfig()), MutableStateFlow(Unit), changes)

    private fun first(person: Flow<Tile.Person?>) = runBlocking { withTimeout(TIMEOUT) { person.first() } }

    private fun call(number: String?) =
        mapOf(Calls.NUMBER to number, Calls.TYPE to Calls.MISSED_TYPE, Calls.DATE to System.currentTimeMillis() - 1_000)

    private fun contact(name: String?) =
        mapOf(PhoneLookup.LOOKUP_KEY to "a", PhoneLookup.DISPLAY_NAME to name, PhoneLookup.NUMBER to anna.phoneNumber)

    private class FakeProvider : MockContentProvider() {
        var rows: (Uri) -> List<Map<String, Any?>> = { emptyList() }

        override fun query(
            uri: Uri,
            projection: Array<String>?,
            selection: String?,
            selectionArgs: Array<String>?,
            sortOrder: String?,
        ): Cursor {
            val columns = projection.orEmpty()
            return MatrixCursor(columns).apply { rows(uri).forEach { row -> addRow(columns.map(row::getValue)) } }
        }
    }

    private companion object {
        const val TIMEOUT = 5_000L
    }
}
