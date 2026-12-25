package dev.kalugaman.grandtap.call

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import dev.kalugaman.grandtap.exploringByTouch
import dev.kalugaman.grandtap.shell
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CallerTest {
    @get:Rule
    val calls = Calls()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val caller = Caller(context)

    @Test
    fun callsTheNumberExactlyAsItWasSaved() {
        val numbers = listOf("+1 (555) 010-0100", "*100#", "555 0100,,123")

        assertEquals(List(3) { CallResult.PLACED }, numbers.map(caller::call))

        assertEquals(List(3) { Intent.ACTION_CALL }, calls.placed.map { it.action })
        assertEquals(numbers, calls.placed.map { it.data?.schemeSpecificPart })
    }

    @Test
    fun opensTheDiallerWithoutThePermissionToCall() {
        calls.refused = setOf(Intent.ACTION_CALL)

        assertEquals(CallResult.IN_DIALLER, caller.call("555 0100"))

        assertEquals(listOf(Intent.ACTION_CALL, Intent.ACTION_DIAL), calls.placed.map { it.action })
        assertEquals("555 0100", calls.placed.map { it.data?.schemeSpecificPart }.last())
    }

    @Test
    fun saysThatThereIsNothingToCallWith() {
        calls.refused = setOf(Intent.ACTION_CALL, Intent.ACTION_DIAL)

        assertEquals(CallResult.IMPOSSIBLE, caller.call("555 0100"))
    }

    @Test
    @SdkSuppress(minSdkVersion = Build.VERSION_CODES.Q)
    fun opensTheDiallerForAnEmergencyNumber() {
        assertEquals(CallResult.IN_DIALLER, caller.call("112"))

        assertEquals(listOf(Intent.ACTION_DIAL), calls.placed.map { it.action })
    }

    @Test
    fun placesNoSecondCallWhileThePhoneRingsOrIsInACall() {
        val busy = Caller(context) { true }

        assertEquals(CallResult.BUSY, busy.call("555 0100"))
        assertEquals(emptyList<Intent>(), calls.placed)
    }

    @Test
    @SdkSuppress(minSdkVersion = Build.VERSION_CODES.Q)
    fun opensTheDiallerForAnEmergencyNumberAlsoDuringACall() {
        assertEquals(CallResult.IN_DIALLER, Caller(context) { true }.call("112"))
    }

    /** That it sees a call cannot be tested without making one. */
    @Test
    fun mayAskThePhoneWhetherItIsBusy() {
        shell("pm grant ${context.packageName} ${Manifest.permission.READ_PHONE_STATE}")

        assertEquals(PackageManager.PERMISSION_GRANTED, context.checkSelfPermission(Manifest.permission.READ_PHONE_STATE))
        assertEquals(CallResult.PLACED, caller.call("555 0100"))
    }

    @Test
    fun givesAScreenReaderMoreTime() {
        assertEquals(3_000L, caller.countdownMillis)

        exploringByTouch { assertEquals(10_000L, caller.countdownMillis) }
    }
}
