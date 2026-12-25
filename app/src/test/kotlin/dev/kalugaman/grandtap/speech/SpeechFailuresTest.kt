package dev.kalugaman.grandtap.speech

import org.junit.Assert.assertEquals
import org.junit.Test

class SpeechFailuresTest {
    private val main = Thread("main")
    private val another = Thread("AsyncTask #1")
    private val ended = mutableListOf<Throwable>()
    private val failures = SpeechFailures(main) { _, failure -> ended += failure }

    private val broken = IllegalStateException("The engine is broken").from("android.speech.tts.TextToSpeech\$Connection")

    @Test
    fun `a broken engine does not end the app`() {
        failures.uncaughtException(another, RuntimeException("An error occurred while executing doInBackground()", broken))

        assertEquals(emptyList<Throwable>(), ended)
    }

    @Test
    fun `any other failure still does`() {
        val ours = IllegalStateException("A bug").from("dev.kalugaman.grandtap.home.HomeActivity")

        failures.uncaughtException(another, ours)
        // Without its main thread the app would hang, which is worse than a new start.
        failures.uncaughtException(main, broken)

        assertEquals(listOf<Throwable>(ours, broken), ended)
    }

    private fun Exception.from(className: String) = apply { stackTrace = arrayOf(StackTraceElement(className, "run", null, 1)) }
}
