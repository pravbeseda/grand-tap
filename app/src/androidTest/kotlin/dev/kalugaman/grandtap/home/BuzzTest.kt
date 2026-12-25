package dev.kalugaman.grandtap.home

import android.content.Context
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.kalugaman.grandtap.shell
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BuzzTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun buzzesAlsoWhenTouchFeedbackIsOff() {
        val usual = shell("settings get $FEEDBACK").trim()
        shell("settings put $FEEDBACK 0")
        try {
            Thread.sleep(REPORTED)
            val before = buzzes()

            context.buzz()

            Thread.sleep(REPORTED)
            assertEquals(1, (buzzes() - before).size)
        } finally {
            shell(if (usual == "null") "settings delete $FEEDBACK" else "settings put $FEEDBACK $usual")
        }
    }

    /** What the phone has done for this app; on a phone without a motor, what it was asked to do. */
    private fun buzzes(): Set<String> {
        val service = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) "vibrator_manager" else "vibrator"
        return shell("dumpsys $service")
            .lines()
            .filter { context.packageName in it && "ignored" !in it }
            .map { it.trim() }
            .toSet()
    }

    private companion object {
        const val FEEDBACK = "system haptic_feedback_enabled"
        const val REPORTED = 400L
    }
}
