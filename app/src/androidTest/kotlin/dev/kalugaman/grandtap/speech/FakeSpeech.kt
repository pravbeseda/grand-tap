package dev.kalugaman.grandtap.speech

import android.os.SystemClock
import android.provider.Settings.Secure.TTS_DEFAULT_SYNTH
import androidx.test.platform.app.InstrumentationRegistry
import dev.kalugaman.grandtap.shell
import org.junit.rules.ExternalResource

/** Makes [FakeEngine] the speech engine of the phone for the time of a test, and knows what it was told to say. */
class FakeSpeech : ExternalResource() {
    private val engine = InstrumentationRegistry.getInstrumentation().context.packageName
    private var usual = NONE

    val said: List<String>
        get() = shell("run-as $engine cat files/said").lines().filter { it.isNotEmpty() }

    override fun before() {
        usual = shell("settings get secure $TTS_DEFAULT_SYNTH").trim()
        shell("run-as $engine rm -rf files")
        choose(engine)
    }

    override fun after() = choose(usual)

    /** Android ignores an engine that is neither chosen nor a part of the system, so an emulator without one is left without speech. */
    fun remove() = choose(NONE)

    /** Takes the voice for a [language] off the phone; the engine still offers it. */
    fun offerForDownload(language: String) {
        shell("run-as $engine mkdir -p files")
        shell("run-as $engine touch files/download-$language")
    }

    private fun choose(engine: String) {
        shell(if (engine == NONE) "settings delete secure $TTS_DEFAULT_SYNTH" else "settings put secure $TTS_DEFAULT_SYNTH $engine")
    }

    fun waitFor(phrase: String) {
        val deadline = SystemClock.elapsedRealtime() + TIMEOUT
        while (phrase !in said) {
            check(SystemClock.elapsedRealtime() < deadline) { "Said only $said" }
            Thread.sleep(100)
        }
    }

    private companion object {
        const val NONE = "null"

        /** An engine has 10 seconds to start. */
        const val TIMEOUT = 15_000L
    }
}
