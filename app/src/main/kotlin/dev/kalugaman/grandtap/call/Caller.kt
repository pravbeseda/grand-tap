package dev.kalugaman.grandtap.call

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.telecom.TelecomManager
import android.telephony.PhoneNumberUtils
import android.telephony.TelephonyManager
import android.view.accessibility.AccessibilityManager
import dev.kalugaman.grandtap.home.tryToStart

private const val COUNTDOWN_MILLIS = 3_000
private const val SCREEN_READER_COUNTDOWN_MILLIS = 10_000

private const val EMERGENCY_NUMBER_DIGITS = 3

enum class CallResult {
    PLACED,

    /** The number is filled in, and the user has to press the button. */
    IN_DIALLER,

    /** The phone rings or is in a call. */
    BUSY,

    /** There is nothing to call with. */
    IMPOSSIBLE,
}

/** Places calls, after a countdown that the home screen shows. */
class Caller(
    private val context: Context,
    private val isInCall: () -> Boolean = context::isInPhoneCall,
) {
    /** A screen reader first has to say who is being called and how to stop it, and may ask for even more time. */
    val countdownMillis: Long
        get() {
            val accessibility = context.getSystemService(AccessibilityManager::class.java)
            val reader = accessibility.isTouchExplorationEnabled
            val millis = if (reader) SCREEN_READER_COUNTDOWN_MILLIS else COUNTDOWN_MILLIS
            return if (reader && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                accessibility.getRecommendedTimeoutMillis(millis, AccessibilityManager.FLAG_CONTENT_CONTROLS).toLong()
            } else {
                millis.toLong()
            }
        }

    /** Android 17 calls an emergency number at once, so it goes to the dialler here, and even when the phone seems busy. */
    fun call(number: String): CallResult {
        // Not Uri.parse: it takes the # of a service code for the start of a fragment and drops it.
        val tel = Uri.fromParts("tel", number, null)
        val emergency = isEmergency(number)
        return when {
            !emergency && isInCall() -> CallResult.BUSY
            !emergency && context.tryToStart(Intent(Intent.ACTION_CALL, tel)) -> CallResult.PLACED
            context.tryToStart(Intent(Intent.ACTION_DIAL, tel)) -> CallResult.IN_DIALLER
            else -> CallResult.IMPOSSIBLE
        }
    }

    /** Android 8 and 9 tell only through a deprecated method, so there every number that is short enough counts as one. */
    private fun isEmergency(number: String): Boolean =
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                context.getSystemService(TelephonyManager::class.java).isEmergencyNumber(number)
            } else {
                PhoneNumberUtils.stripSeparators(number).let { it.length in 1..EMERGENCY_NUMBER_DIGITS && it.all(Char::isDigit) }
            }
        } catch (ignored: IllegalStateException) {
            false
        } catch (ignored: UnsupportedOperationException) {
            false
        }
}

/**
 * Also while it rings: Android would answer a second call with a small dialog, or put the first one on hold. Calls of messengers
 * do not count. Without the permission the app may not call either, and the dialler opens.
 */
private fun Context.isInPhoneCall(): Boolean =
    try {
        getSystemService(TelecomManager::class.java).isInManagedCall
    } catch (ignored: SecurityException) {
        false
    }
