package dev.kalugaman.grandtap.speech

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.SystemClock
import android.provider.Settings.Secure.TTS_DEFAULT_SYNTH
import android.speech.tts.TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE
import androidx.test.platform.app.InstrumentationRegistry
import dev.kalugaman.grandtap.shell
import org.junit.Assume.assumeTrue
import org.junit.rules.ExternalResource

/** Makes [FakeEngine] the speech engine of the phone for the time of a test, and knows what it was told to say. */
class FakeSpeech : ExternalResource() {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    val engine: String = InstrumentationRegistry.getInstrumentation().context.packageName
    private var usual = NONE

    val said: List<String>
        get() = shell("run-as $engine cat files/said").lines().filter { it.isNotEmpty() }

    override fun before() {
        usual = shell("settings get secure $TTS_DEFAULT_SYNTH").trim()
        shell("run-as $engine rm -rf files")
        choose(engine)
    }

    override fun after() = choose(usual)

    /** Skips the test on a phone with an engine of its own, which would speak instead. Pico, on Android 8, crashes at times. */
    fun remove() {
        val engines = context.packageManager.queryIntentServices(Intent(INTENT_ACTION_TTS_SERVICE), 0)
        assumeTrue(engines.none { it.serviceInfo.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0 })
        choose(NONE)
    }

    /** What the helper does in the settings of Android when the engine is broken. */
    fun chooseAnother() = choose("com.example.engine")

    /** Takes the voice for a [language] off the phone; the engine still offers it. */
    fun offerForDownload(language: String) {
        shell("run-as $engine mkdir -p files")
        shell("run-as $engine touch files/download-$language")
    }

    /** As an engine that was never meant to speak this [language]. */
    fun forget(language: String) {
        shell("run-as $engine mkdir -p files")
        shell("run-as $engine touch files/unknown-$language")
    }

    /** As an update of the engine does. `am force-stop` would end the test with it. */
    fun stopEngine() {
        shell("run-as $engine kill ${shell("pidof $engine").trim()}")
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
