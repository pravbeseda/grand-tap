package dev.kalugaman.grandtap.home

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.provider.AlarmClock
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
import dev.kalugaman.grandtap.activities
import dev.kalugaman.grandtap.call.Calls
import dev.kalugaman.grandtap.call.MissedCall
import dev.kalugaman.grandtap.config.LauncherConfig
import dev.kalugaman.grandtap.config.Tile
import dev.kalugaman.grandtap.config.withTile
import dev.kalugaman.grandtap.exploringByTouch
import dev.kalugaman.grandtap.isShown
import dev.kalugaman.grandtap.save
import dev.kalugaman.grandtap.shell
import dev.kalugaman.grandtap.speech.FakeSpeech
import dev.kalugaman.grandtap.tapUntil
import dev.kalugaman.grandtap.waitInRealTime
import kotlinx.coroutines.CompletableDeferred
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
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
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
    fun fillTiles() = app.save(configured)

    @After
    fun reset() {
        app.missedCall.value = null
        app.nextAlarm.value = null
        app.light = false
        app.lightIsReady = CompletableDeferred(Unit)
        app.lightIsAsked = false
        app.save(LauncherConfig())
    }

    @Test
    fun callsOnceWhenTheCountdownEnds() =
        duringTheCountdown {
            speech.waitFor(text(R.string.calling, "Anna"))
            pass(3_800)
            assertEquals(0, calls.placed.size)

            pass(400)
            assertEquals(listOf("555 0100"), calls.placed.map { call -> call.data?.schemeSpecificPart })
            assertEquals("The tiles look like a cancelled call", false, compose.isShown(tiles))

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
                waitInRealTime { scenario.state == Lifecycle.State.CREATED }
                pass(10_000)
                assertEquals(0, calls.placed.size)
            } finally {
                shell("input keyevent KEYCODE_WAKEUP")
                shell("wm dismiss-keyguard")
            }
            waitInRealTime { scenario.state == Lifecycle.State.RESUMED }

            assertCancelled()
        }

    /** The notification shade takes the focus the same way, without a pause. */
    @Test
    fun aWindowOnTopCancels() =
        duringTheCountdown { scenario ->
            lateinit var dialog: AlertDialog
            scenario.onActivity { dialog = AlertDialog.Builder(it).setMessage("On top").show() }
            waitInRealTime { text(R.string.cancelled) in speech.said }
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
            compose.tapUntil(tiles) { compose.isShown(notFound) }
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
        app.save(configured.withTile(1) { Tile.App("Gone", emptyApp, Activity::class.java.name) })
        onTheHomeScreen { scenario ->
            // Not `tapUntil`: once the app has opened there is nothing left to tap.
            Thread.sleep(2 * QUIET_MILLIS)
            compose.onNode(tiles).performClick()

            speech.waitFor(text(R.string.opening, "Gone"))
            waitInRealTime { scenario.state == Lifecycle.State.CREATED }
            shell("input keyevent KEYCODE_BACK")
            waitInRealTime { scenario.state == Lifecycle.State.RESUMED }
        }
    }

    @Test
    fun theFlashlightSaysWhetherItIsOn() {
        app.save(configured.withTile(2) { Tile.Flashlight("Light") })
        onTheHomeScreen {
            for ((isOn, phrase) in listOf(true to R.string.flashlight_on, false to R.string.flashlight_off)) {
                compose.tapUntil(hasText("Light")) { app.light == isOn }
                speech.waitFor(text(phrase))
            }
        }
    }

    @Test
    fun aFlashlightThatDoesNotWorkIsReported() {
        app.light = null
        app.save(configured.withTile(2) { Tile.Flashlight("Light") })
        onTheHomeScreen {
            compose.tapUntil(hasText("Light")) { compose.isShown(hasContentDescription(text(R.string.flashlight_fails))) }

            speech.waitFor(text(R.string.flashlight_fails))
        }
    }

    /** A camera can be slow to answer. Whoever has gone on to call by then would lose the call. */
    @Test
    fun aLateAnswerOfTheFlashlightLeavesTheCallAlone() {
        app.light = null
        app.lightIsReady = CompletableDeferred()
        app.save(configured.withTile(2) { Tile.Flashlight("Light") })
        onTheHomeScreen {
            compose.tapUntil(hasText("Light")) { app.lightIsAsked }
            compose.tapUntil(hasText("Anna")) { compose.isShown(calling) }

            app.lightIsReady.complete(Unit)
            Thread.sleep(500)
            pass(4_100)

            assertEquals(1, calls.placed.size)
        }
    }

    @Test
    fun everythingWorksWithSpeechOff() {
        app.save(configured.copy(speechEnabled = false))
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
        app.save(configured.withTile(0) { Tile.Person(name, "555 0100") })
        try {
            onTheHomeScreen { scenario ->
                action(scenario) {
                    val countdown = hasContentDescription(text(R.string.calling, name), substring = true)
                    compose.tapUntil(hasText(name)) { compose.isShown(countdown) }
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
    fun theClockSaysTheTimeTheWeekdayTheBatteryAndTheAlarm() =
        withTheCharger(connected = false) {
            onTheHomeScreen {
                waitFor(hasContentDescription(text(R.string.battery_level, 80)))
                val time =
                    compose
                        .onNode(clock)
                        .fetchSemanticsNode()
                        .config[SemanticsProperties.Text]
                        .single()

                val weekday = LocalDate.now().dayOfWeek.getDisplayName(TextStyle.FULL_STANDALONE, app.resources.configuration.locales[0])
                val phrase = "$time, $weekday. ${text(R.string.battery_level, 80)}. ${text(R.string.no_alarm)}"

                compose.tapUntil(clock) { phrase in speech.said }
            }
        }

    @Test
    fun theClockSaysWhenTheNextAlarmRings() =
        onTheHomeScreen {
            val tomorrow = LocalDate.now().plusDays(1).atTime(7, 30)
            app.nextAlarm.value = tomorrow.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val phrase = text(R.string.alarm_tomorrow, if (DateFormat.is24HourFormat(app)) "7:30" else "7:30 AM")
            waitFor(hasContentDescription(phrase))

            compose.tapUntil(clock) { speech.said.any { it.endsWith(". $phrase") } }
        }

    /** The clock app asks for a permission, so a real one has to open. */
    @Test
    fun theAlarmOpensTheClockAppOfThePhone() {
        val clocks = activities("-a ${AlarmClock.ACTION_SHOW_ALARMS}").map { it.packageName }.distinct()
        assumeTrue("This image has no clock app", clocks.isNotEmpty())

        val activities = { shell("dumpsys activity activities").lines().filter { "Hist" in it } }

        // The app is never stopped to start afresh: on a real phone that would take the alarms of its owner away.
        onTheHomeScreen { scenario ->
            compose.tapUntil(hasContentDescription(text(R.string.no_alarm))) { scenario.state != Lifecycle.State.RESUMED }

            speech.waitFor(text(R.string.opening, text(R.string.alarm)))
            waitInRealTime { activities().any { line -> clocks.any { "$it/" in line } } }
        }
    }

    @Test
    fun theClockAlsoSaysThatThePhoneIsOnTheCharger() =
        withTheCharger(connected = true) {
            onTheHomeScreen {
                val level = text(R.string.battery_level_charging, 80)
                waitFor(hasContentDescription(level))

                compose.tapUntil(clock) { speech.said.any { ". $level. " in it } }
            }
        }

    @Test
    fun saysThatTheChargerWasConnectedAndDisconnected() =
        withTheCharger(connected = false) {
            onTheHomeScreen {
                waitFor(hasContentDescription(text(R.string.battery_level, 80)))
                assertEquals(emptyList<String>(), speech.said)

                shell(CONNECT)
                speech.waitFor(text(R.string.charger_connected))

                shell(DISCONNECT)
                speech.waitFor(text(R.string.charger_disconnected))
            }
        }

    /** Who is being called matters more, and the clock still tells about the charger. */
    @Test
    fun theChargerDoesNotInterruptTheCountdown() =
        withTheCharger(connected = false) {
            duringTheCountdown {
                speech.waitFor(text(R.string.calling, "Anna"))

                shell(CONNECT)
                Thread.sleep(3_000)

                compose.onNode(calling).assertExists()
                assertEquals(listOf(text(R.string.calling, "Anna")), speech.said)
            }
        }

    /** The question is gone before the plug has settled, and "Closed" must be heard to its end. */
    @Test
    fun theChargerDoesNotInterruptTheEndOfAQuestion() =
        withTheCharger(connected = false) {
            onTheMissedCall {
                Thread.sleep(QUIET_MILLIS)
                shell(CONNECT)
                compose.onNode(hasText(text(R.string.close))).performClick()

                speech.waitFor(text(R.string.closed))
                Thread.sleep(3_000)
                assertEquals(false, text(R.string.charger_connected) in speech.said)
            }
        }

    /** What happened behind another app is old news. */
    @Test
    fun saysNothingAboutAChargerThatWasConnectedElsewhere() =
        withTheCharger(connected = false) {
            onTheHomeScreen { scenario ->
                waitFor(hasContentDescription(text(R.string.battery_level, 80)))
                scenario.moveToState(Lifecycle.State.CREATED)
                shell(CONNECT)
                Thread.sleep(3_000)

                scenario.moveToState(Lifecycle.State.RESUMED)
                waitFor(hasContentDescription(text(R.string.battery_level_charging, 80)))
                Thread.sleep(3_000)

                assertEquals(emptyList<String>(), speech.said)
            }
        }

    @Test
    fun aMissedCallIsCalledBackAfterTheSameCountdown() =
        onTheMissedCall {
            // Android writes a narrow space before "PM".
            val time = DateFormat.getTimeFormat(app).format(Date(missedAt)).replace('\u202f', ' ')
            speech.waitFor("${text(R.string.missed_call, "Boris")}. ${text(R.string.today)}, $time")

            compose.tapUntil(
                hasText(text(R.string.call_back)),
            ) { compose.isShown(hasContentDescription(text(R.string.calling, "Boris"), substring = true)) }
            pass(4_100)

            assertEquals(listOf(boris.phoneNumber), calls.placed.map { call -> call.data?.schemeSpecificPart })
        }

    @Test
    fun aMissedCallIsClosedWithoutACall() =
        onTheMissedCall {
            compose.tapUntil(hasText(text(R.string.close))) { compose.isShown(tiles) }

            speech.waitFor(text(R.string.closed))
            waitInRealTime { closedCalls() == setOf(missedAt) }
            assertNoCall()
        }

    /** A day ago is always yesterday. */
    @Test
    fun saysThatACallCameYesterday() =
        onTheMissedCall(missedAt - 24 * 60 * 60 * 1_000) {
            waitInRealTime { speech.said.any { "${text(R.string.missed_call, "Boris")}. ${text(R.string.yesterday)}, " in it } }
        }

    /** For example when the phone is full. */
    @Test
    fun saysSoWhenAMissedCallCannotBeClosed() {
        // The settings are written to this file first.
        val obstacle = File(app.filesDir, "config.json.tmp")
        try {
            onTheMissedCall {
                check(File(obstacle, "in the way").mkdirs())

                compose.tapUntil(hasText(text(R.string.close))) { compose.isShown(hasContentDescription(text(R.string.cannot_close))) }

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
                waitInRealTime { closedCalls() == setOf(missedAt) }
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

            compose.tapUntil(clock) { speech.said.any { it.endsWith(". ${text(R.string.missed_call, "Boris")}") } }
        }

    private fun withTheCharger(
        connected: Boolean,
        action: () -> Unit,
    ) {
        shell(DISCONNECT)
        shell("dumpsys battery set level 80")
        if (connected) shell(CONNECT)
        try {
            action()
        } finally {
            shell("dumpsys battery reset")
        }
    }

    private fun onTheMissedCall(
        date: Long = missedAt,
        action: (ActivityScenario<HomeActivity>) -> Unit,
    ) = onTheHomeScreen {
        app.missedCall.value = MissedCall(boris, date)
        compose.tapUntil(missed("Boris")) { compose.isShown(hasText(text(R.string.call_back))) }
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
            compose.tapUntil(hasText("Anna")) { compose.isShown(calling) }
            action(it)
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

    private fun waitFor(matcher: SemanticsMatcher) = waitInRealTime { compose.isShown(matcher) }

    private fun text(
        @StringRes id: Int,
        vararg arguments: Any,
    ) = app.getString(id, *arguments)

    private companion object {
        /** Until Android has shown its dialog about a crash, if there is one coming. */
        const val CRASH_DIALOG_MILLIS = 3_000L

        const val CONNECT = "dumpsys battery set ac 1"
        const val DISCONNECT = "dumpsys battery unplug"

        val clock = SemanticsMatcher.keyIsDefined(SemanticsActions.OnLongClick)
    }
}
