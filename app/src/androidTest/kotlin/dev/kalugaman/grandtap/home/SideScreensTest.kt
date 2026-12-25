package dev.kalugaman.grandtap.home

import android.content.Intent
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
import dev.kalugaman.grandtap.shell
import dev.kalugaman.grandtap.speech.FakeSpeech
import kotlinx.coroutines.runBlocking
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
    private val home = hasText(app.getString(R.string.back_to_home))
    private val daughter = hasText("Daughter")
    private val boris = hasText("Boris")
    private val configured =
        LauncherConfig(setupDone = true)
            .withTile(0) { Tile.Person("Daughter", "555 0100") }
            .withTile(12) { Tile.Person("Boris", "555 0101") }

    @Before
    fun fillTiles() = save(configured)

    @After
    fun reset() = save(LauncherConfig())

    @Test
    fun aSwipeOpensTheScreenAndTheHomeButtonOnItLeadsBack() =
        onTheRightScreen {
            speech.waitFor(rightScreen)

            tapUntil(home) { isShown(daughter) }

            speech.waitFor(mainScreen)
        }

    @Test
    fun aTapRightAfterTheSwipeCallsNobodyAndALaterOneThePersonOnTheScreen() =
        onTheRightScreen { scenario ->
            compose.onNode(boris).performClick()
            compose.waitForIdle()
            assertEquals("The finger may have been on its way to the daughter", false, isShown(calling("Boris")))

            tapUntil(boris) { isShown(calling("Boris")) }
            compose.mainClock.advanceTimeBy(4_100)
            compose.waitForIdle()

            assertEquals(listOf("555 0101"), calls.placed.map { call -> call.data?.schemeSpecificPart })
            assertEquals("Nothing may be said into the call", false, mainScreen in speech.said)

            scenario.moveToState(Lifecycle.State.STARTED).moveToState(Lifecycle.State.RESUMED)

            speech.waitFor(mainScreen)
        }

    @Test
    fun afterACancelledCallTheSameFingerFindsTheDaughter() =
        onTheRightScreen {
            tapUntil(boris) { isShown(calling("Boris")) }
            tapUntil(calling("Boris")) { isShown(daughter) }
            speech.waitFor("${app.getString(R.string.cancelled)}. $mainScreen")

            tapUntil(daughter) { isShown(calling("Daughter")) }

            assertEquals(0, calls.placed.size)
        }

    @Test
    fun anAppThatIsGoneLeadsToTheMainScreenToo() {
        save(configured.withTile(12) { Tile.App("Boris", "com.example.gone", "com.example.gone.Main") })
        onTheRightScreen {
            val notFound = hasContentDescription(app.getString(R.string.app_not_found))
            tapUntil(boris) { isShown(notFound) }

            compose.mainClock.advanceTimeBy(3_100)

            waitUntil { isShown(daughter) }
            speech.waitFor(mainScreen)
        }
    }

    @Test
    fun backLeadsToTheMainScreenWhereTheNextTapWaitsASecond() =
        onTheRightScreen { scenario ->
            Thread.sleep(QUIET_MILLIS)
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            waitUntil { isShown(daughter) }

            compose.onNode(daughter).performClick()

            compose.waitForIdle()
            assertEquals(false, isShown(calling("Daughter")))
            assertEquals(Lifecycle.State.RESUMED, scenario.state)
        }

    /** On the home screen it starts the activity that is already there. */
    @Test
    fun theHomeButtonOfThePhoneLeadsToTheMainScreen() =
        onTheRightScreen { scenario ->
            scenario.onActivity { it.startActivity(Intent(it, HomeActivity::class.java)) }

            waitUntil { isShown(daughter) }
            speech.waitFor(mainScreen)
        }

    @Test
    fun anAppThatWasInFrontLeadsToTheMainScreen() =
        onTheRightScreen { scenario ->
            scenario.moveToState(Lifecycle.State.STARTED).moveToState(Lifecycle.State.RESUMED)

            waitUntil { isShown(daughter) }
        }

    @Test
    fun thePhoneWakesUpOnTheMainScreenAndSaysNothing() =
        onTheRightScreen {
            sleepAndWakeUp { Thread.sleep(1_500) }

            waitUntil { isShown(daughter) }
            assertEquals(listOf(rightScreen), speech.said)
        }

    /** Android may not even pause the screen for it. */
    @Test
    fun aVeryShortSleepLeadsToTheMainScreenToo() =
        onTheRightScreen {
            sleepAndWakeUp {}

            waitUntil { isShown(daughter) }
        }

    /** Android may not even pause the screen for it, and the user cannot see the countdown any more. */
    @Test
    fun aVeryShortSleepCancelsACallToo() =
        onTheRightScreen {
            tapUntil(boris) { isShown(calling("Boris")) }

            shell("input keyevent KEYCODE_SLEEP KEYCODE_WAKEUP")
            shell("wm dismiss-keyguard")

            waitUntil { isShown(daughter) }
            assertEquals(0, calls.placed.size)
        }

    @Test
    fun aScreenThatLosesItsLastTileGivesWayToTheMainOne() =
        onTheRightScreen {
            save(configured.withTile(12) { Tile.Empty })

            waitUntil { isShown(daughter) }
        }

    private fun onTheRightScreen(action: (ActivityScenario<HomeActivity>) -> Unit) =
        ActivityScenario.launch(HomeActivity::class.java).use {
            // The first second of a screen ignores swipes.
            waitUntil {
                if (isShown(daughter)) compose.onRoot().performTouchInput { swipeLeft() }
                compose.waitForIdle()
                isShown(boris)
            }
            assertEquals(false, isShown(daughter))
            speech.waitFor(rightScreen)
            action(it)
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

    private fun tapUntil(
        target: SemanticsMatcher,
        condition: () -> Boolean,
    ) = waitUntil {
        if (isShown(target)) compose.onNode(target).performClick()
        compose.waitForIdle()
        condition()
    }

    private fun isShown(matcher: SemanticsMatcher) = compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()

    /** On the real clock: `compose.waitUntil` would run a countdown down. */
    private fun waitUntil(condition: () -> Boolean) {
        repeat(100) {
            if (condition()) return
            Thread.sleep(50)
        }
        error("Waited in vain")
    }

    private fun save(config: LauncherConfig) {
        runBlocking { app.configStore.update { config } }
    }
}
