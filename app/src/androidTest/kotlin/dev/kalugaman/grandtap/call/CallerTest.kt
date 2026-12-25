package dev.kalugaman.grandtap.call

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import dev.kalugaman.grandtap.exploringByTouch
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
    @SdkSuppress(minSdkVersion = Build.VERSION_CODES.Q)
    fun placesNoSecondCallWhileThePhoneRingsOrIsInACall() {
        for (mode in listOf(AudioManager.MODE_RINGTONE, AudioManager.MODE_IN_CALL)) {
            soundingAs(mode) {
                assertEquals(CallResult.BUSY, caller.call("555 0100"))
                assertEquals(emptyList<Intent>(), calls.placed)
                assertEquals(CallResult.IN_DIALLER, caller.call("112"))
            }
            calls.placed.clear()
        }
        soundingAs(AudioManager.MODE_IN_COMMUNICATION) { assertEquals(CallResult.PLACED, caller.call("555 0100")) }
    }

    @Test
    fun givesAScreenReaderMoreTime() {
        assertEquals(3_000L, caller.countdownMillis)

        exploringByTouch { assertEquals(10_000L, caller.countdownMillis) }
    }

    /** Only the shell may pretend that there is a call. */
    @RequiresApi(Build.VERSION_CODES.Q)
    private fun soundingAs(
        mode: Int,
        action: () -> Unit,
    ) {
        val audio = context.getSystemService(AudioManager::class.java)
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        automation.adoptShellPermissionIdentity()
        try {
            audio.mode = mode
            repeat(100) { if (audio.mode != mode) Thread.sleep(20) }
            assertEquals(mode, audio.mode)
            action()
        } finally {
            audio.mode = AudioManager.MODE_NORMAL
            automation.dropShellPermissionIdentity()
        }
    }
}
