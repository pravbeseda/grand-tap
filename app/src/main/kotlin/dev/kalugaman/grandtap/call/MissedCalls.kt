package dev.kalugaman.grandtap.call

import android.content.ContentResolver
import android.database.ContentObserver
import android.net.Uri
import android.provider.CallLog.Calls
import android.provider.ContactsContract.PhoneLookup
import dev.kalugaman.grandtap.config.LauncherConfig
import dev.kalugaman.grandtap.config.Tile
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.retryWhen

private const val DAY_MILLIS = 24 * 60 * 60 * 1000L

/** A declined call is left out: it was not missed, and it does not settle a missed one. */
private val COUNTED = setOf(Calls.MISSED_TYPE, Calls.INCOMING_TYPE, Calls.OUTGOING_TYPE, Calls.ANSWERED_EXTERNALLY_TYPE)

class LoggedCall(
    val number: String,
    val type: Int,
    val date: Long,
)

/** Somebody from the contacts. All numbers of one person have the same [key], and [person] has the one that was asked for. */
class Contact(
    val key: String,
    val person: Tile.Person,
)

/** A call from somebody who can be called back; [date] is in epoch millis. */
data class MissedCall(
    val person: Tile.Person,
    val date: Long,
)

/** The last call of a person whom the user has neither called nor talked to since; never one of a stranger or a closed one. */
fun missedCall(
    calls: List<LoggedCall>,
    config: LauncherConfig,
    installed: Long,
    now: Long,
    contact: (String) -> Contact?,
): MissedCall? =
    calls
        .filter { it.number.isNotEmpty() && it.type in COUNTED && it.date in maxOf(installed, now - DAY_MILLIS)..now }
        .sortedByDescending { it.date }
        // The last call of a number is enough, and every name takes a query.
        .distinctBy { it.number }
        .mapNotNull { call -> contact(call.number)?.let { it to call } }
        .distinctBy { (caller) -> caller.key }
        .find { (_, call) -> call.type == Calls.MISSED_TYPE && call.date !in config.closedCalls }
        ?.let { (caller, call) -> MissedCall(caller.asOnTile(config.allTiles.filterIsInstance<Tile.Person>(), contact), call.date) }

/** Forgets the closed calls that are too old to be shown anyway. */
fun LauncherConfig.closing(
    call: MissedCall,
    now: Long,
): LauncherConfig = copy(closedCalls = closedCalls.filter { it >= now - DAY_MILLIS }.toSet() + call.date)

/** Another number of a person on a tile gets the name and the photo of the tile, but stays the number to call back. */
private fun Contact.asOnTile(
    tiles: List<Tile.Person>,
    contact: (String) -> Contact?,
): Tile.Person {
    val own = tiles.map { it to contact(it.phoneNumber) }.filter { (_, known) -> known?.key == key }
    val same = own.find { (_, known) -> known?.person?.phoneNumber == person.phoneNumber }
    return same?.first ?: own.firstOrNull()?.first?.copy(phoneNumber = person.phoneNumber) ?: person
}

/** Watches the call log. The [minutes] let a call expire and a failed reading be tried again while the home screen stays on. */
class MissedCalls(
    private val phone: ContentResolver,
    installed: Long,
    config: Flow<LauncherConfig>,
    minutes: Flow<Any>,
    changes: Flow<Unit> = phone.changes(Calls.CONTENT_URI),
    io: CoroutineDispatcher = Dispatchers.IO,
) {
    /** Null also while the phone lets the app see no calls or no contacts. */
    val call: Flow<MissedCall?> =
        combine(config, minutes, changes) { current, _, _ ->
            missedCall(calls(), current, installed, System.currentTimeMillis(), ::contact)
        }.retryWhen { _, _ ->
            emit(null)
            minutes.drop(1).first()
            true
        }.flowOn(io)

    private fun calls(): List<LoggedCall> =
        phone
            .query(Calls.CONTENT_URI, arrayOf(Calls.NUMBER, Calls.TYPE, Calls.DATE), null, null, null)
            ?.use { row ->
                List(row.count) {
                    row.moveToPosition(it)
                    LoggedCall(row.getString(0).orEmpty(), row.getInt(1), row.getLong(2))
                }
            }.orEmpty()

    /** With the number as it is saved, because the one in the call log may only look like it. */
    private fun contact(number: String): Contact? {
        val address = Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
        val columns = arrayOf(PhoneLookup.LOOKUP_KEY, PhoneLookup.DISPLAY_NAME, PhoneLookup.NUMBER)
        return phone.query(address, columns, null, null, null)?.use { row ->
            if (!row.moveToFirst()) return null
            val saved = row.getString(2)
            Contact(row.getString(0), Tile.Person(row.getString(1) ?: saved, saved))
        }
    }
}

/** One event at once and one after every change. Fails when the app may not read [uri]. */
fun ContentResolver.changes(uri: Uri): Flow<Unit> =
    callbackFlow {
        val observer =
            object : ContentObserver(null) {
                override fun onChange(selfChange: Boolean) {
                    trySend(Unit)
                }
            }
        registerContentObserver(uri, true, observer)
        trySend(Unit)
        awaitClose { unregisterContentObserver(observer) }
    }.conflate()
