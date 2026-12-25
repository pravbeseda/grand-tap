package dev.kalugaman.grandtap.home

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.text.format.DateFormat
import android.view.MotionEvent
import androidx.annotation.StringRes
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import dev.kalugaman.grandtap.R
import dev.kalugaman.grandtap.TestApp
import dev.kalugaman.grandtap.call.Calls
import dev.kalugaman.grandtap.call.MissedCall
import dev.kalugaman.grandtap.config.LauncherConfig
import dev.kalugaman.grandtap.config.Tile
import dev.kalugaman.grandtap.config.withTile
import dev.kalugaman.grandtap.exploringByTouch
import dev.kalugaman.grandtap.shell
import dev.kalugaman.grandtap.speech.FakeSpeech
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.Date

/** What the tiles and the clock do. The countdown runs on the clock of the test, the first second of a screen on the real one. */
@RunWith(AndroidJUnit4::class)
class ActionsTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    @get:Rule
    val calls = Calls()

    @get:Rule
    val speech = FakeSpeech()

    private val app = ApplicationProvider.getApplicationContext<TestApp>()
    private val calling = hasContentDescription(text(R.string.calling, "Anna"), substring = true)
    private val tiles = hasText("Gone")
    private val boris = Tile.Person("Boris", "555 0101")
    private val missedAt = System.currentTimeMillis()
    private val configured =
        LauncherConfig(setupDone = true)
            .withTile(0) { Tile.Person("Anna", "555 0100") }
            .withTile(1) { Tile.App("Gone", "com.example.gone", "com.example.gone.Main") }

    @Before
    fun fillTiles() = save(configured)

    @After
    fun reset() {
        app.missedCall.value = null
        save(LauncherConfig())
    }

    @Test
    fun callsOnceWhenTheCountdownEnds() =
        duringTheCountdown {
            speech.waitFor(text(R.string.calling, "Anna"))
            pass(3_800)
            assertEquals(0, calls.placed.size)

            pass(400)
            assertEquals(listOf("555 0100"), calls.placed.map { call -> call.data?.schemeSpecificPart })
            assertEquals("The tiles look like a cancelled call", false, isShown(tiles))

            pass(10_000)
            waitFor(tiles)
            assertEquals(1, calls.placed.size)
            assertEquals(listOf(text(R.string.calling, "Anna")), speech.said)
        }

    @Test
    fun aTouchCancelsButNotInTheFirstSecond() =
        duringTheCountdown {
            compose.onNode(calling).performClick()
            compose.waitForIdle()
            compose.onNode(calling).assertExists()
            Thread.sleep(QUIET_MILLIS)

            compose.onNode(calling).performClick()

            assertCancelled()
        }

    @Test
    fun backCancels() =
        duringTheCountdown { scenario ->
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }

            assertCancelled()
        }

    /** On the home screen itself it only pauses the screen for a moment and does not even take the focus. */
    @Test
    fun theHomeButtonCancels() =
        duringTheCountdown { scenario ->
            scenario.onActivity { it.startActivity(Intent(it, HomeActivity::class.java)) }

            assertCancelled()
        }

    @Test
    fun aNewActivityDoesNotGoOnWithTheCall() =
        duringTheCountdown { scenario ->
            scenario.recreate()

            assertNoCall()
        }

    @Test
    fun lockingThePhoneCancels() =
        duringTheCountdown { scenario ->
            try {
                shell("input keyevent KEYCODE_SLEEP")
                waitUntil { scenario.state == Lifecycle.State.CREATED }
                pass(10_000)
                assertEquals(0, calls.placed.size)
            } finally {
                shell("input keyevent KEYCODE_WAKEUP")
                shell("wm dismiss-keyguard")
            }
            waitUntil { scenario.state == Lifecycle.State.RESUMED }

            assertCancelled()
        }

    /** The notification shade takes the focus the same way, without a pause. */
    @Test
    fun aWindowOnTopCancels() =
        duringTheCountdown { scenario ->
            lateinit var dialog: AlertDialog
            scenario.onActivity { dialog = AlertDialog.Builder(it).setMessage("On top").show() }
            waitUntil { text(R.string.cancelled) in speech.said }
            scenario.onActivity { dialog.dismiss() }

            assertCancelled()
        }

    /** As while the call screen is coming up. The call would wait for the user to come back. */
    @Test
    fun aTapOnAScreenThatIsOnItsWayOutStartsNoCall() =
        onTheHomeScreen { scenario ->
            val anna =
                compose
                    .onNode(hasText("Anna"))
                    .fetchSemanticsNode()
                    .boundsInWindow.center
            scenario.moveToState(Lifecycle.State.STARTED)
            Thread.sleep(QUIET_MILLIS)
            scenario.onActivity {
                val now = SystemClock.uptimeMillis()
                for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                    it.window.decorView.dispatchTouchEvent(MotionEvent.obtain(now, now, action, anna.x, anna.y, 0))
                }
            }
            scenario.moveToState(Lifecycle.State.RESUMED)

            pass(10_000)

            assertEquals(0, calls.placed.size)
            assertEquals(emptyList<String>(), speech.said)
        }

    @Test
    fun aRemovedAppIsReportedForThreeSeconds() =
        onTheHomeScreen {
            val notFound = hasContentDescription(text(R.string.app_not_found))
            tapUntil(tiles) { isShown(notFound) }
            speech.waitFor(text(R.string.app_not_found))
            pass(2_800)
            compose.onNode(notFound).assertExists()

            pass(300)

            waitFor(tiles)
        }

    @Test
    fun aPhoneThatCannotCallSaysSo() {
        calls.refused = setOf(Intent.ACTION_CALL, Intent.ACTION_DIAL)
        duringTheCountdown {
            pass(4_100)

            waitFor(hasContentDescription(text(R.string.cannot_call)))
            speech.waitFor(text(R.string.cannot_call))
        }
    }

    /** Nobody answers in the dialler until its button is pressed. */
    @Test
    fun theDiallerComesWithAHint() {
        calls.refused = setOf(Intent.ACTION_CALL)
        duringTheCountdown {
            pass(4_100)

            speech.waitFor(text(R.string.press_green_button))
        }
    }

    @Test
    fun saysWhichAppOpens() {
        val emptyApp = InstrumentationRegistry.getInstrumentation().context.packageName
        save(configured.withTile(1) { Tile.App("Gone", emptyApp, Activity::class.java.name) })
        onTheHomeScreen { scenario ->
            // Not `tapUntil`: once the app has opened there is nothing left to tap.
            Thread.sleep(2 * QUIET_MILLIS)
            compose.onNode(tiles).performClick()

            speech.waitFor(text(R.string.opening, "Gone"))
            waitUntil { scenario.state == Lifecycle.State.CREATED }
            shell("input keyevent KEYCODE_BACK")
            waitUntil { scenario.state == Lifecycle.State.RESUMED }
        }
    }

    @Test
    fun everythingWorksWithSpeechOff() {
        save(configured.copy(speechEnabled = false))
        duringTheCountdown {
            pass(4_100)

            assertEquals(1, calls.placed.size)
            assertEquals(emptyList<String>(), speech.said)
        }
    }

    @Test
    fun callsAlsoWithoutASpeechEngine() {
        speech.remove()
        duringTheCountdown {
            pass(4_100)

            assertEquals(1, calls.placed.size)
        }
    }

    /** Android 8 shows a dialog over the home screen for every crash, newer versions only for the second one within two minutes. */
    @Test
    fun anEngineThatCrashesCostsNoCall() = callsTwiceWhileTheEngineCrashes("throw")

    /** Not on newer versions, which show one dialog for an app and no other for the next two minutes. */
    @Test
    @SdkSuppress(maxSdkVersion = Build.VERSION_CODES.O_MR1)
    fun anEngineThatCrashesInNativeCodeCostsNoCall() = callsTwiceWhileTheEngineCrashes("signal")

    /** The dialog of the crash is dealt with; what comes next is the notification shade or a call. */
    @Test
    @SdkSuppress(maxSdkVersion = Build.VERSION_CODES.O_MR1)
    fun aWindowOnTopCancelsAlsoAfterACrashOfTheEngine() =
        withAnEngineThatCrashesOn("signal") { scenario, call ->
            call()
            lateinit var dialog: AlertDialog
            scenario.onActivity { dialog = AlertDialog.Builder(it).setMessage("On top").show() }

            waitFor(tiles)
            scenario.onActivity { dialog.dismiss() }
            assertNoCall()
        }

    /** As when the memory runs low: there is no dialog, so whatever covers the countdown is something else. */
    @Test
    fun aWindowOnTopCancelsAlsoAfterTheEngineHasGone() =
        withAnEngineThatCrashesOn("die") { scenario, call ->
            call()
            lateinit var dialog: AlertDialog
            scenario.onActivity { dialog = AlertDialog.Builder(it).setMessage("On top").show() }

            waitFor(tiles)
            scenario.onActivity { dialog.dismiss() }
            assertNoCall()
        }

    private fun callsTwiceWhileTheEngineCrashes(name: String) =
        withAnEngineThatCrashesOn(name) { scenario, call ->
            for (number in 1..2) {
                call()
                scenario.onActivity { assertEquals("A dialog is in front of call $number", true, it.hasWindowFocus()) }
                pass(4_100)
                assertEquals(number, calls.placed.size)
                pass(3_100)
                waitFor(tiles)
            }
        }

    /** Gives [action] a way to start the countdown and to wait for the crash. */
    private fun withAnEngineThatCrashesOn(
        name: String,
        action: (scenario: ActivityScenario<HomeActivity>, call: () -> Unit) -> Unit,
    ) {
        save(configured.withTile(0) { Tile.Person(name, "555 0100") })
        try {
            onTheHomeScreen { scenario ->
                action(scenario) {
                    tapUntil(hasText(name)) { isShown(hasContentDescription(text(R.string.calling, name), substring = true)) }
                    Thread.sleep(CRASH_DIALOG_MILLIS)
                }
            }
        } finally {
            shell("am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS")
            // The next test wants to hear the engine again, and a phrase that was said ends the row of crashes.
            while (app.engineWatch.needsRest) Thread.sleep(100)
            app.speaker.say("well again")
            speech.waitFor("well again")
        }
    }

    /** The app itself is silent then, and the tiles alone do not tell a cancelled call from any other end. */
    @Test
    fun aScreenReaderReadsThatTheCallWasCancelled() =
        exploringByTouch {
            duringTheCountdown {
                Thread.sleep(QUIET_MILLIS)
                compose.onNode(calling).performSemanticsAction(SemanticsActions.OnClick)

                waitFor(hasContentDescription(text(R.string.cancelled)))
                pass(3_100)
                assertNoCall()
            }
        }

    @Test
    fun theClockSaysTheTimeAndTheBattery() {
        shell("dumpsys battery unplug")
        shell("dumpsys battery set level 80")
        try {
            onTheHomeScreen {
                waitFor(hasContentDescription(text(R.string.battery_level, 80)))
                val time =
                    compose
                        .onNode(clock)
                        .fetchSemanticsNode()
                        .config[SemanticsProperties.Text]
                        .single()

                tapUntil(clock) { "$time. ${text(R.string.battery_level, 80)}" in speech.said }
            }
        } finally {
            shell("dumpsys battery reset")
        }
    }

    @Test
    fun aMissedCallIsCalledBackAfterTheSameCountdown() =
        onTheMissedCall {
            // Android writes a narrow space before "PM".
            val time = DateFormat.getTimeFormat(app).format(Date(missedAt)).replace('\u202f', ' ')
            speech.waitFor("${text(R.string.missed_call, "Boris")}. ${text(R.string.today)}, $time")

            tapUntil(
                hasText(text(R.string.call_back)),
            ) { isShown(hasContentDescription(text(R.string.calling, "Boris"), substring = true)) }
            pass(4_100)

            assertEquals(listOf(boris.phoneNumber), calls.placed.map { call -> call.data?.schemeSpecificPart })
        }

    @Test
    fun aMissedCallIsClosedWithoutACall() =
        onTheMissedCall {
            tapUntil(hasText(text(R.string.close))) { isShown(tiles) }

            speech.waitFor(text(R.string.closed))
            waitUntil { closedCalls() == setOf(missedAt) }
            assertNoCall()
        }

    /** A day ago is always yesterday. */
    @Test
    fun saysThatACallCameYesterday() =
        onTheMissedCall(missedAt - 24 * 60 * 60 * 1_000) {
            waitUntil { speech.said.any { "${text(R.string.missed_call, "Boris")}. ${text(R.string.yesterday)}, " in it } }
        }

    /** For example when the phone is full. */
    @Test
    fun saysSoWhenAMissedCallCannotBeClosed() {
        // The settings are written to this file first.
        val obstacle = File(app.filesDir, "config.json.tmp")
        try {
            onTheMissedCall {
                check(File(obstacle, "in the way").mkdirs())

                tapUntil(hasText(text(R.string.close))) { isShown(hasContentDescription(text(R.string.cannot_close))) }

                speech.waitFor(text(R.string.cannot_close))
                assertEquals(emptySet<Long>(), closedCalls())
            }
        } finally {
            obstacle.deleteRecursively()
        }
    }

    @Test
    fun aScreenReaderReadsThatAMissedCallWasClosed() =
        exploringByTouch {
            onTheMissedCall {
                Thread.sleep(QUIET_MILLIS)
                compose.onNode(hasText(text(R.string.close))).performSemanticsAction(SemanticsActions.OnClick)

                waitFor(hasContentDescription(text(R.string.closed)))
                waitUntil { closedCalls() == setOf(missedAt) }
            }
        }

    /** Also the way out for somebody who has not understood the question. */
    @Test
    fun leavingAMissedCallChangesNothing() {
        val ways: List<(ActivityScenario<HomeActivity>) -> Unit> =
            listOf(
                { scenario -> scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() } },
                { scenario -> scenario.onActivity { it.startActivity(Intent(it, HomeActivity::class.java)) } },
                { pass(60_100) },
            )

        for (leave in ways) {
            onTheMissedCall {
                leave(it)

                waitFor(missed("Boris"))
                assertEquals(emptySet<Long>(), closedCalls())
                assertEquals(emptyList<Intent>(), calls.placed)
            }
        }
    }

    /** The name may change while the finger is on its way. */
    @Test
    fun aTapOnAMissedCallThatHasJustChangedIsIgnored() =
        onTheHomeScreen {
            app.missedCall.value = MissedCall(Tile.Person("Anna", "555 0100"), missedAt)
            waitFor(missed("Anna"))
            Thread.sleep(2 * QUIET_MILLIS)

            val changed = SystemClock.uptimeMillis()
            app.missedCall.value = MissedCall(boris, missedAt)
            waitFor(missed("Boris"))
            compose.onNode(missed("Boris")).performClick()
            assumeTrue("The phone is too slow for this test", SystemClock.uptimeMillis() - changed < QUIET_MILLIS)
            compose.waitForIdle()

            compose.onNode(missed("Boris")).assertExists()
            assertEquals(emptyList<String>(), speech.said)
        }

    @Test
    fun theClockAlsoSaysWhoWasMissed() =
        onTheHomeScreen {
            app.missedCall.value = MissedCall(boris, missedAt)

            tapUntil(clock) { speech.said.any { it.endsWith(". ${text(R.string.missed_call, "Boris")}") } }
        }

    private fun onTheMissedCall(
        date: Long = missedAt,
        action: (ActivityScenario<HomeActivity>) -> Unit,
    ) = onTheHomeScreen {
        app.missedCall.value = MissedCall(boris, date)
        tapUntil(missed("Boris")) { isShown(hasText(text(R.string.call_back))) }
        action(it)
    }

    private fun closedCalls() =
        runBlocking {
            app.configStore.config
                .first()
                .closedCalls
        }

    private fun missed(name: String) = hasContentDescription(text(R.string.missed_call, name))

    private fun onTheHomeScreen(action: (ActivityScenario<HomeActivity>) -> Unit) =
        ActivityScenario.launch(HomeActivity::class.java).use {
            waitFor(tiles)
            action(it)
        }

    private fun duringTheCountdown(action: (ActivityScenario<HomeActivity>) -> Unit) =
        onTheHomeScreen {
            tapUntil(hasText("Anna")) { isShown(calling) }
            action(it)
        }

    /** The first second of a screen ignores taps, and a turned phone shows the screen twice. */
    private fun tapUntil(
        target: SemanticsMatcher,
        condition: () -> Boolean,
    ) = waitUntil {
        if (isShown(target)) compose.onNode(target).performClick()
        compose.waitForIdle()
        condition()
    }

    private fun assertCancelled() {
        speech.waitFor(text(R.string.cancelled))
        assertNoCall()
    }

    private fun assertNoCall() {
        waitFor(tiles)
        pass(10_000)
        assertEquals(0, calls.placed.size)
    }

    /** Lets the countdown go on; real time does not move it. */
    private fun pass(millis: Long) {
        compose.mainClock.advanceTimeBy(millis)
        compose.waitForIdle()
    }

    private fun waitFor(matcher: SemanticsMatcher) = waitUntil { isShown(matcher) }

    private fun isShown(matcher: SemanticsMatcher) = compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()

    /** On the real clock: `compose.waitUntil` would run the countdown down. */
    private fun waitUntil(condition: () -> Boolean) {
        repeat(100) {
            if (condition()) return
            Thread.sleep(50)
        }
        error("Waited in vain")
    }

    private fun text(
        @StringRes id: Int,
        vararg arguments: Any,
    ) = app.getString(id, *arguments)

    private fun save(config: LauncherConfig) {
        runBlocking { app.configStore.update { config } }
    }

    private companion object {
        /** Until Android has shown its dialog about a crash, if there is one coming. */
        const val CRASH_DIALOG_MILLIS = 3_000L

        val clock = SemanticsMatcher.keyIsDefined(SemanticsActions.OnLongClick)
    }
}
