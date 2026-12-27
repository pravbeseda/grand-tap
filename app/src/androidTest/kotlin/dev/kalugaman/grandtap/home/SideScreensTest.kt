package dev.kalugaman.grandtap.home

import android.content.Intent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.kalugaman.grandtap.R
import dev.kalugaman.grandtap.TestApp
import dev.kalugaman.grandtap.call.Calls
import dev.kalugaman.grandtap.config.LauncherConfig
import dev.kalugaman.grandtap.config.Tile
import dev.kalugaman.grandtap.config.withTile
import dev.kalugaman.grandtap.isShown
import dev.kalugaman.grandtap.save
import dev.kalugaman.grandtap.shell
import dev.kalugaman.grandtap.speech.FakeSpeech
import dev.kalugaman.grandtap.tapUntil
import dev.kalugaman.grandtap.waitInRealTime
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Boris stands on the right screen where the daughter stands on the main one, and the user may not have noticed the swipe. */
@RunWith(AndroidJUnit4::class)
class SideScreensTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    @get:Rule
    val calls = Calls()

    @get:Rule
    val speech = FakeSpeech()

    private val app = ApplicationProvider.getApplicationContext<TestApp>()
    private val rightScreen = app.getString(R.string.right_screen)
    private val mainScreen = app.getString(R.string.main_screen)
    private val daughter = hasText("Daughter")
    private val boris = hasText("Boris")
    private val calling = app.getString(R.string.calling, "Boris")
    private val configured =
        LauncherConfig(setupDone = true)
            .withTile(0) { Tile.Person("Daughter", "555 0100") }
            .withTile(16) { Tile.Person("Boris", "555 0101") }

    @Before
    fun fillTiles() = app.save(configured)

    @After
    fun reset() = app.save(LauncherConfig())

    @Test
    fun aSwipeOpensTheScreenAndTheSameOneLeadsBack() =
        onTheRightScreen {
            swipeFrom(boris, to = daughter)

            speech.waitFor(mainScreen)
        }

    @Test
    fun aTapRightAfterTheSwipeCallsNobodyAndALaterOneThePersonOnTheScreen() =
        onTheRightScreen { scenario ->
            compose.onNode(boris).performClick()
            compose.waitForIdle()
            assertEquals("The finger may have been on its way to the daughter", false, compose.isShown(calling("Boris")))

            compose.tapUntil(boris) { compose.isShown(calling("Boris")) }
            compose.mainClock.advanceTimeBy(4_100)
            compose.waitForIdle()

            assertEquals(listOf("555 0101"), calls.placed.map { call -> call.data?.schemeSpecificPart })

            // Android comes back here for a moment before it shows the call, which then outlasts what stands in front of the tiles.
            scenario.moveToState(Lifecycle.State.STARTED).moveToState(Lifecycle.State.RESUMED).moveToState(Lifecycle.State.STARTED)
            compose.mainClock.advanceTimeBy(3_100)
            Thread.sleep(500)
            assertEquals("Nothing may be said into the call", listOf(rightScreen, calling), speech.said)

            scenario.moveToState(Lifecycle.State.RESUMED)

            speech.waitFor(mainScreen)
            waitInRealTime { compose.isShown(daughter) }
        }

    /** The finger may still rest on the glass when the second after the turn is over, and tremble when it lifts. */
    @Test
    fun aTapRightAfterASlowSwipeCallsNobody() =
        onTheRightScreen {
            swipeAndRest()
            compose.onRoot().performTouchInput { up() }

            compose.onNode(daughter).performClick()
            compose.waitForIdle()

            assertEquals(false, compose.isShown(calling("Daughter")))
        }

    /** The thumb that holds the phone may have come to rest on the glass in the meantime. */
    @Test
    fun aTapRightAfterASlowSwipeCallsNobodyWhileAnotherFingerRests() =
        onTheRightScreen {
            swipeAndRest()
            compose.onRoot().performTouchInput {
                down(1, bottomCenter - Offset(0f, height / 5f))
                up(0)
            }

            compose.onNode(daughter).performTouchInput {
                down(0, center)
                up(0)
            }
            compose.waitForIdle()

            assertEquals(false, compose.isShown(calling("Daughter")))
        }

    /** TeamViewer does not lift the finger after a swipe. The phone takes it away when the next swipe begins, which must count. */
    @Test
    fun aSwipeCountsRightAfterThePhoneHasTakenTheOldFingerAway() =
        onTheRightScreen {
            swipeAndRest()

            compose.onRoot().performTouchInput {
                cancel()
                swipeLeft()
            }
            compose.waitForIdle()

            assertEquals(true, compose.isShown(boris))
        }

    @Test
    fun aCallThatThePhoneIsSlowToShowIsNotTalkedInto() =
        onTheRightScreen {
            compose.tapUntil(boris) { compose.isShown(calling("Boris")) }

            compose.mainClock.advanceTimeBy(7_200)

            waitInRealTime { compose.isShown(daughter) }
            Thread.sleep(500)
            assertEquals(1, calls.placed.size)
            assertEquals(listOf(rightScreen, calling), speech.said)
        }

    @Test
    fun afterACancelledCallTheSameFingerFindsTheDaughter() =
        onTheRightScreen {
            compose.tapUntil(boris) { compose.isShown(calling("Boris")) }
            compose.tapUntil(calling("Boris")) { compose.isShown(daughter) }
            speech.waitFor("${app.getString(R.string.cancelled)}. $mainScreen")

            compose.tapUntil(daughter) { compose.isShown(calling("Daughter")) }

            assertEquals(0, calls.placed.size)
        }

    @Test
    fun anAppThatIsGoneLeadsToTheMainScreenToo() {
        app.save(configured.withTile(16) { Tile.App("Boris", "com.example.gone", "com.example.gone.Main") })
        onTheRightScreen {
            val notFound = hasContentDescription(app.getString(R.string.app_not_found))
            compose.tapUntil(boris) { compose.isShown(notFound) }

            compose.mainClock.advanceTimeBy(3_100)

            waitInRealTime { compose.isShown(daughter) }
            speech.waitFor(mainScreen)
        }
    }

    @Test
    fun backLeadsToTheMainScreenWhereTheNextTapWaitsASecond() =
        onTheRightScreen { scenario ->
            Thread.sleep(QUIET_MILLIS)
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            waitInRealTime { compose.isShown(daughter) }

            compose.onNode(daughter).performClick()

            compose.waitForIdle()
            assertEquals(false, compose.isShown(calling("Daughter")))
            assertEquals(Lifecycle.State.RESUMED, scenario.state)
        }

    /** On the home screen it starts the activity that is already there. */
    @Test
    fun theHomeButtonOfThePhoneLeadsToTheMainScreen() =
        onTheRightScreen { scenario ->
            scenario.onActivity { it.startActivity(Intent(it, HomeActivity::class.java)) }

            waitInRealTime { compose.isShown(daughter) }
            speech.waitFor(mainScreen)
        }

    @Test
    fun anAppThatWasInFrontLeadsToTheMainScreen() =
        onTheRightScreen { scenario ->
            scenario.moveToState(Lifecycle.State.STARTED).moveToState(Lifecycle.State.RESUMED)

            waitInRealTime { compose.isShown(daughter) }
        }

    @Test
    fun thePhoneWakesUpOnTheMainScreenAndSaysNothing() =
        onTheRightScreen {
            sleepAndWakeUp { Thread.sleep(1_500) }

            waitInRealTime { compose.isShown(daughter) }
            assertEquals(listOf(rightScreen), speech.said)
        }

    /** Android may not even pause the screen for it. */
    @Test
    fun aVeryShortSleepLeadsToTheMainScreenToo() =
        onTheRightScreen {
            sleepAndWakeUp {}

            waitInRealTime { compose.isShown(daughter) }
        }

    /** Android may not even pause the screen for it, and the user cannot see the countdown any more. */
    @Test
    fun aVeryShortSleepCancelsACallToo() =
        onTheRightScreen {
            compose.tapUntil(boris) { compose.isShown(calling("Boris")) }

            shell("input keyevent KEYCODE_SLEEP KEYCODE_WAKEUP")
            shell("wm dismiss-keyguard")

            waitInRealTime { compose.isShown(daughter) }
            assertEquals(0, calls.placed.size)
        }

    @Test
    fun aScreenThatLosesItsLastTileGivesWayToTheMainOne() =
        onTheRightScreen {
            app.save(configured.withTile(16) { Tile.Empty })

            waitInRealTime { compose.isShown(daughter) }
        }

    private fun onTheRightScreen(action: (ActivityScenario<HomeActivity>) -> Unit) =
        ActivityScenario.launch(HomeActivity::class.java).use {
            swipeFrom(daughter, to = boris)
            assertEquals(false, compose.isShown(daughter))
            speech.waitFor(rightScreen)
            action(it)
        }

    /** The first second of a screen ignores swipes. */
    private fun swipeFrom(
        shown: SemanticsMatcher,
        to: SemanticsMatcher,
    ) = waitInRealTime {
        if (compose.isShown(shown)) compose.onRoot().performTouchInput { swipeLeft() }
        compose.waitForIdle()
        compose.isShown(to)
    }

    /** From the right screen to the main one, with a finger that stays on the glass for longer than the quiet second. */
    private fun swipeAndRest() {
        Thread.sleep(QUIET_MILLIS + 100)
        compose.onRoot().performTouchInput {
            down(center)
            moveBy(Offset(-width / 3f, 0f))
        }
        waitInRealTime { compose.isShown(daughter) }
        Thread.sleep(QUIET_MILLIS + 100)
    }

    private fun sleepAndWakeUp(meanwhile: () -> Unit) {
        try {
            shell("input keyevent KEYCODE_SLEEP")
            meanwhile()
        } finally {
            shell("input keyevent KEYCODE_WAKEUP")
            shell("wm dismiss-keyguard")
        }
    }

    private fun calling(name: String) = hasContentDescription(app.getString(R.string.calling, name), substring = true)
}
