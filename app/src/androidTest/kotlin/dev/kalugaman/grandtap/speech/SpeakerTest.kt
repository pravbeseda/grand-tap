package dev.kalugaman.grandtap.speech

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import android.speech.tts.TextToSpeech
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.kalugaman.grandtap.exploringByTouch
import dev.kalugaman.grandtap.shell
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SpeakerTest {
    @get:Rule
    val speech = FakeSpeech()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun saysThePhrase() {
        speaker().say("Calling: Anna")

        speech.waitFor("Calling: Anna")
    }

    /** Google's engine would send the phrase, and the name in it, to its server. */
    @Test
    fun staysSilentWhileTheVoiceIsOnlyOfferedForDownload() {
        speech.offerForDownload("rus")

        assertSilent(speaker(language = "ru"))
    }

    /** The one that the engine prefers is only offered; the British one is on the phone. */
    @Test
    fun takesAnyVoiceOfTheLanguageThatIsOnThePhone() {
        speech.offerForDownload("eng")

        speaker().say("Anna")

        speech.waitFor("Anna")
    }

    @Test
    fun tellsTheHelperWhetherThereIsAVoice() {
        speech.offerForDownload("rus")

        assertEquals(SpeechState(speech.engine, hasVoice = true), stateOf(speaker()))
        assertEquals(SpeechState(speech.engine, hasVoice = false), stateOf(speaker(language = "ru")))
    }

    /** It is on the phone, but nobody chose it, and Android takes only its own engines unasked. */
    @Test
    fun tellsTheHelperThatNoEngineIsChosen() {
        speech.remove()

        assertEquals(SpeechState(engine = null, hasVoice = false), stateOf(speaker()))
    }

    @Test
    fun staysSilentWhenSwitchedOff() = assertSilent(speaker { false })

    @Test
    fun leavesTheTalkingToTalkBack() = exploringByTouch { assertSilent(speaker()) }

    @Test
    fun saysOnlyTheLatestOfThePhrasesThatWaited() {
        val speaker = speaker()

        repeat(50) { speaker.say("$it") }

        speech.waitFor("49")
        assertTrue("${speech.said}", speech.said.size < 10)
    }

    @Test
    fun forgetsThePhraseThatWaitedWhenAskedForSilence() {
        val speaker = speaker()
        speaker.say("one")
        speaker.hush()
        Thread.sleep(SILENCE)

        assertEquals(emptyList<String>(), speech.said)
    }

    @Test
    fun speaksAgainAfterTheEngineDied() = speaksAfter("die")

    /** A second crash within two minutes would put a dialog of Android over the home screen. */
    @Test
    fun leavesAnEngineAloneThatHasJustCrashed() {
        val speaker = speaker(EngineWatch(context))
        speaker.say("die")
        Thread.sleep(SILENCE)

        assertSilent(speaker)
    }

    /** It would crash again and again, and each time cover the home screen. */
    @Test
    fun leavesAnEngineAloneThatDidNotStart() {
        val watch = EngineWatch(context)
        val speaker = speaker(watch)
        speaker.say("refuse")
        speech.waitFor("refuse")

        speaker.say("lost")
        Thread.sleep(ENGINE_START)

        assertEquals(true, watch.needsRest)
    }

    @Test
    fun leavesAnEngineAloneForMuchLongerAfterASecondCrashInARow() {
        val watch = EngineWatch(context, restMillis = 1_000)
        val speaker = speaker(watch)

        speaker.say("die")
        Thread.sleep(2 * SILENCE)
        assertEquals("After the first crash", false, watch.needsRest)

        speaker.say("die")
        Thread.sleep(2 * SILENCE)
        assertEquals("After the second crash", true, watch.needsRest)
    }

    @Test
    fun aPhraseThatWasSaidEndsTheRowOfCrashes() {
        val watch = EngineWatch(context, restMillis = 1_000)
        val speaker = speaker(watch)

        for (phrase in listOf("die", "one", "die")) {
            speaker.say(phrase)
            Thread.sleep(2 * SILENCE)
        }

        assertEquals(false, watch.needsRest)
    }

    /** An idle engine is also stopped for an update. */
    @Test
    fun doesNotTakeTheEndOfAnIdleEngineForACrash() {
        val watch = EngineWatch(context)
        val speaker = speaker(watch)
        speaker.say("one")
        speech.waitFor("one")
        Thread.sleep(SILENCE)
        speech.stopEngine()
        Thread.sleep(SILENCE)
        assertEquals("A window on top would not cancel a call", false, watch.closeCrashDialog())

        speaker.say("two")

        speech.waitFor("two")
    }

    /** Android asks the engine on a thread of its own, where the answer would end the app. */
    @Test
    fun speaksAgainAfterTheEngineRefusedToStart() = speaksAfter("refuse")

    @Test
    fun speaksAgainAfterAnExceptionOfTheEngine() {
        var broken = true
        val speaker = speaker { check(!broken).let { true } }
        speaker.say("one")
        Thread.sleep(SILENCE)
        broken = false

        speaker.say("two")

        speech.waitFor("two")
    }

    @Test
    fun leavesNoConnectionsBehind() {
        val speaker = speaker()

        val open =
            List(10) { n ->
                speaker.say("phrase $n")
                speech.waitFor("phrase $n")
                Thread.sleep(300)
                shell("dumpsys activity services FakeEngine").lines().count { "ConnectionRecord{" in it }
            }

        assertEquals("$open", open.first(), open.last())
    }

    @Test
    fun theManifestLetsTheAppSeeSpeechEngines() {
        assumeTrue("Android 10 and older show every app", Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)

        val visible = shell("dumpsys package ${context.packageName}").lines().single { "queriesIntents=" in it }

        assertTrue(visible, TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE in visible)
    }

    /** Its list of voices would not help, and the helper has to choose another engine. */
    @Test
    fun anEngineThatDoesNotKnowTheLanguageIsNoneForTheHelper() {
        speech.forget("rus")

        assertEquals(SpeechState(engine = null, hasVoice = false), stateOf(speaker(language = "ru")))
        assertEquals(SpeechState(speech.engine, hasVoice = true), stateOf(speaker()))
    }

    /** The helper has repaired it and now wants to hear it. */
    @Test
    fun aVoiceThatTheHelperSeesEndsTheRestOfTheEngine() {
        val watch = EngineWatch(context)
        val speaker = speaker(watch)
        speaker.say("die")
        Thread.sleep(SILENCE)
        assertEquals(true, watch.needsRest)

        assertEquals(true, stateOf(speaker).hasVoice)

        speaker.say("Anna")
        speech.waitFor("Anna")
    }

    /** Its voice may still be on its way when the helper leaves, so no check has found it yet. */
    @Test
    fun theRestOfACrashedEngineDoesNotSilenceAnotherOne() {
        val watch = EngineWatch(context)
        speaker(watch).say("die")
        Thread.sleep(SILENCE)
        assertEquals(true, watch.needsRest)

        speech.chooseAnother()

        assertEquals(false, watch.needsRest)
    }

    @Test
    fun theCrashesOfAnotherEngineAreCountedAnew() {
        val watch = EngineWatch(context, restMillis = 500)
        watch.onCrash()
        speech.chooseAnother()

        watch.onCrash()

        assertEquals(true, watch.needsRest)
        Thread.sleep(700)
        assertEquals("As long as after a second crash in a row", false, watch.needsRest)
    }

    /** The next phrase would only bring it down again. */
    @Test
    fun anEngineThatDoesNotStartForTheHelperIsLeftAloneToo() {
        val watch = EngineWatch(context)
        val speaker = speaker(watch)
        speaker.say("refuse")
        speech.waitFor("refuse")

        assertEquals(SpeechState(engine = null, hasVoice = false), stateOf(speaker))

        assertEquals(true, watch.needsRest)
    }

    private fun stateOf(speaker: Speaker) = runBlocking { speaker.state() }

    private fun speaksAfter(breaking: String) {
        val speaker = speaker()
        speaker.say(breaking)
        Thread.sleep(SILENCE)
        speaker.say("lost")
        Thread.sleep(SILENCE)

        speaker.say("two")

        speech.waitFor("two")
    }

    private fun assertSilent(speaker: Speaker) {
        speaker.say("Anna")
        Thread.sleep(SILENCE)

        assertEquals(emptyList<String>(), speech.said)
    }

    private fun speaker(
        watch: EngineWatch = EngineWatch(context, restMillis = 0),
        language: String = "en",
        isEnabled: suspend () -> Boolean = { true },
    ): Speaker {
        val phone = Configuration().apply { setLocales(LocaleList.forLanguageTags(language)) }
        return Speaker(context.createConfigurationContext(phone), watch, isEnabled = isEnabled)
    }

    private companion object {
        /** Long enough for a phrase to be said if there was one coming. */
        const val SILENCE = 1_500L

        /** An engine has 10 seconds to start. */
        const val ENGINE_START = 11_500L
    }
}
