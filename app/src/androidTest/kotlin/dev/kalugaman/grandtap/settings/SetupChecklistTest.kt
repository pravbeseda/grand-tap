package dev.kalugaman.grandtap.settings

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.telecom.TelecomManager
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.core.app.ActivityOptionsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.kalugaman.grandtap.R
import dev.kalugaman.grandtap.speech.SpeechState
import kotlinx.coroutines.awaitCancellation
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SetupChecklistTest {
    @get:Rule
    val compose = createComposeRule()

    private val opened = mutableListOf<List<Intent>>()
    private var refusals = 0
    private var allows = false
    private var state = PhoneState(isAllowed = false, asksForSim = true, isHome = false)
    private var speech = SpeechState(ENGINE, hasVoice = false)

    private val screen =
        object : LifecycleOwner, ActivityResultRegistryOwner {
            override val lifecycle = LifecycleRegistry(this)

            /** Answers without a question, as the phone does after the last "no" of the helper. */
            override val activityResultRegistry =
                object : ActivityResultRegistry() {
                    override fun <I, O> onLaunch(
                        requestCode: Int,
                        contract: ActivityResultContract<I, O>,
                        input: I,
                        options: ActivityOptionsCompat?,
                    ) {
                        dispatchResult(requestCode, (input as Array<*>).associateWith { allows })
                    }
                }
        }

    @Test
    fun everyOpenPointLeadsToThePlaceWhereItIsSettled() {
        show()

        for (point in listOf(R.string.sim_open, R.string.voice_missing, R.string.home_screen_open)) tap(point)

        val pages =
            listOf(
                listOf(TelecomManager.ACTION_CHANGE_PHONE_ACCOUNTS),
                listOf(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA, TTS_SETTINGS),
                listOf(Settings.ACTION_HOME_SETTINGS),
            )
        assertEquals(pages, opened.map { it.map(Intent::getAction) })
        assertEquals("Another engine would get the voice", ENGINE, opened[1].first().`package`)
    }

    /** Where an engine was installed but not chosen, its list of voices would lead nowhere. */
    @Test
    fun aPhoneThatCannotSpeakLeadsToTheChoiceOfAnEngine() {
        speech = SpeechState(engine = null, hasVoice = false)
        show()

        tap(R.string.voice_no_engine)

        assertEquals(listOf(listOf(TTS_SETTINGS)), opened.map { it.map(Intent::getAction) })
    }

    /** Android does not stop a screen that is left for only a second or two. */
    @Test
    fun seesWhatHasChangedWhenTheHelperComesBack() {
        show()
        find(R.string.home_screen_open).assertIsDisplayed()

        moveTo(Lifecycle.State.STARTED)
        state = PhoneState(isAllowed = true, asksForSim = false, isHome = true)
        speech = SpeechState(ENGINE, hasVoice = true)
        moveTo(Lifecycle.State.RESUMED)

        for (point in listOf(R.string.permissions_done, R.string.voice_done, R.string.home_screen_done)) find(point).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.sim)).assertDoesNotExist()
    }

    /** A download goes on in the background, and neither the notification shade nor the recent apps leave the page. */
    @Test
    fun noticesAVoiceThatArrivesWhileThePageIsOpen() {
        show()
        find(R.string.voice_missing).assertIsDisplayed()

        speech = SpeechState(ENGINE, hasVoice = true)
        compose.mainClock.advanceTimeBy(6_000)
        compose.waitForIdle()

        find(R.string.voice_done).assertIsDisplayed()
    }

    /** One that crashes at its start would do so again and again. */
    @Test
    fun asksAnEngineThatDoesNotWorkOnlyOnce() {
        speech = SpeechState(engine = null, hasVoice = false)
        var questions = 0
        show { speech.also { questions++ } }

        compose.mainClock.advanceTimeBy(60_000)
        compose.waitForIdle()

        assertEquals(1, questions)
    }

    /** Nothing on the home screen tells it, and the way out may come before the last point. */
    @Test
    fun tellsHowToComeBack() {
        show()

        find(R.string.way_back).assertIsDisplayed()
    }

    @Test
    fun doesNotWaitForTheEngine() {
        show { awaitCancellation() }

        find(R.string.voice_checking).assertIsDisplayed()
        find(R.string.home_screen_open).assertIsDisplayed()
    }

    @Test
    fun leadsOnWhenThePhoneNoLongerAsksForPermissions() {
        show()

        tap(R.string.choose_person_hint)

        assertEquals(1, refusals)
    }

    @Test
    fun staysWhenThePermissionsAreGiven() {
        allows = true
        show()

        tap(R.string.choose_person_hint)

        assertEquals(0, refusals)
        assertEquals(emptyList<List<Intent>>(), opened)
    }

    private fun show(speech: suspend () -> SpeechState = { this.speech }) {
        moveTo(Lifecycle.State.RESUMED)
        compose.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides screen, LocalActivityResultRegistryOwner provides screen) {
                SetupChecklist(phone = { state }, speech, onOpen = { opened += it }, onRefused = { refusals++ }, onHome = {})
            }
        }
    }

    private fun moveTo(next: Lifecycle.State) = compose.runOnUiThread { screen.lifecycle.currentState = next }

    private fun tap(point: Int) {
        find(point).performClick()
        compose.waitForIdle()
    }

    private fun find(point: Int) =
        compose.run {
            onNode(hasScrollAction()).performScrollToNode(hasText(text(point)))
            onNodeWithText(text(point))
        }

    private fun text(id: Int) = ApplicationProvider.getApplicationContext<Context>().getString(id)

    private companion object {
        const val ENGINE = "com.example.engine"
        const val TTS_SETTINGS = "com.android.settings.TTS_SETTINGS"
    }
}
