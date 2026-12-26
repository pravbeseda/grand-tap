package dev.kalugaman.grandtap.settings

import android.app.Activity
import android.app.Instrumentation.ActivityMonitor
import android.app.Instrumentation.ActivityResult
import android.content.Intent
import android.content.pm.ActivityInfo
import android.provider.Settings
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.kalugaman.grandtap.GrandTapApp
import dev.kalugaman.grandtap.R
import dev.kalugaman.grandtap.config.LauncherConfig
import dev.kalugaman.grandtap.config.Tile
import dev.kalugaman.grandtap.config.withTile
import dev.kalugaman.grandtap.home.HOLD_MILLIS
import dev.kalugaman.grandtap.home.HomeActivity
import dev.kalugaman.grandtap.installedApps
import dev.kalugaman.grandtap.isShown
import dev.kalugaman.grandtap.save
import dev.kalugaman.grandtap.shell
import dev.kalugaman.grandtap.speech.FakeSpeech
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(AndroidJUnit4::class)
class SettingsActivityTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    /** The checklist looks for a voice. */
    @get:Rule
    val speech = FakeSpeech()

    private val app = ApplicationProvider.getApplicationContext<GrandTapApp>()
    private val anna = Tile.Person("Anna", "555 0100")

    @Before
    @After
    fun reset() = app.save(LauncherConfig())

    @Test
    fun opensAfterHoldingTheClockAndTypingTheCode() {
        ActivityScenario.launch(HomeActivity::class.java).use {
            waitFor(clock)
            compose.onNode(clock).performTouchInput {
                down(center)
                advanceEventTime(HOLD_MILLIS + 100)
                up()
            }
            waitFor(showsTheCode)
            compose.codeOnTheScreen().forEach(compose::typeDigit)
            waitFor(hasText(text(R.string.all_apps)))

            compose.onNodeWithText(text(R.string.finish_setup)).performClick()
            waitFor(hasText(text(R.string.voice_done)))
            compose.onNodeWithText(text(R.string.back_to_home)).performClick()

            waitFor(clock)
            compose.waitUntil(TIMEOUT) { compose.onAllNodesWithContentDescription(text(R.string.add_tile)).fetchSemanticsNodes().isEmpty() }
            assertEquals(true, saved().setupDone)
        }
    }

    @Test
    fun needsNoVoiceWhenSpeechIsOff() {
        app.save(LauncherConfig(speechEnabled = false))
        onTheChecklist {
            waitFor(hasText(text(R.string.home_screen)))

            compose.onNodeWithText(text(R.string.voice)).assertDoesNotExist()
        }
    }

    /** The engine of the tests has no list of voices, so the next page is the one of Android. */
    @Test
    fun opensTheFirstPageThatThePhoneHas() {
        val android = "com.android.settings.TTS_SETTINGS"
        onTheChecklist {
            waitFor(hasText(text(R.string.voice_done)))

            assertEquals(listOf("android.speech.tts.engine.INSTALL_TTS_DATA", android), pagesAskedForBy(R.string.voice, android))
        }
    }

    @Test
    fun theMenuLeadsToTheChoiceOfTheDefaultLauncher() =
        ActivityScenario.launch<SettingsActivity>(SettingsActivity.locked(app)).use {
            waitFor(showsTheCode)
            compose.codeOnTheScreen().forEach(compose::typeDigit)
            waitFor(hasText(text(R.string.speech)))
            compose.onNode(hasScrollAction()).performScrollToNode(hasText(text(R.string.default_launcher)))

            val pages = pagesAskedForBy(R.string.default_launcher, Settings.ACTION_HOME_SETTINGS)

            assertEquals(listOf(Settings.ACTION_HOME_SETTINGS), pages)
        }

    @Test
    fun fallingAsleepReturnsToTheHomeScreen() {
        ActivityScenario.launch<SettingsActivity>(SettingsActivity.locked(app)).use { scenario ->
            waitFor(showsTheCode)
            sleepAndWakeUpAtHome(scenario)
        }
    }

    @Test
    fun fallingAsleepOnAScreenAboveTheSettingsReturnsToTheHomeScreen() {
        val another = installedApps().first { it.packageName != app.packageName }
        ActivityScenario.launch<SettingsActivity>(SettingsActivity.locked(app)).use { scenario ->
            waitFor(showsTheCode)
            scenario.onActivity { it.startActivity(Intent().setComponent(another)) }
            compose.waitUntil(TIMEOUT) { scenario.state == Lifecycle.State.CREATED }

            sleepAndWakeUpAtHome(scenario)
        }
    }

    @Test
    fun aTileOpenedFromTheHomeScreenLeadsOnToTheMenuAndThenHome() {
        ActivityScenario.launch<SettingsActivity>(SettingsActivity.forTile(app, 0)).use { scenario ->
            waitFor(hasText(text(R.string.choose_app)))
            compose.onNodeWithContentDescription(text(R.string.back)).performClick()
            waitFor(hasText(text(R.string.way_back)))

            shell("input keyevent KEYCODE_BACK")

            compose.waitUntil(TIMEOUT) { scenario.state == Lifecycle.State.DESTROYED }
        }
    }

    /** Six tiles are filled one after another, and the next one must not land on the main screen. */
    @Test
    fun aTileOfASideScreenIsFilledAndLeadsBackToItsScreen() {
        val first = runBlocking { app.installedApps.list() }.first().label
        ActivityScenario.launch<SettingsActivity>(SettingsActivity.forTile(app, 16)).use {
            waitFor(hasText(text(R.string.choose_app)))
            compose.onNodeWithText(text(R.string.choose_app)).performClick()
            waitFor(hasText(first))
            compose.onAllNodesWithText(first).onFirst().performClick()
            waitFor(hasText(text(R.string.clear_tile)))
            assertEquals(first, saved().rightTiles[4].label)

            compose.onNodeWithContentDescription(text(R.string.back)).performClick()

            waitFor(hasText(text(R.string.right_screen).replace(' ', '\n')) and isSelected())
            compose.onAllNodesWithText(first).onFirst().assertExists()
        }
    }

    /** The first tile of another screen would be somebody else. */
    @Test
    fun theMenuComesBackWithTheScreenThatWasChosenThere() {
        val first = runBlocking { app.installedApps.list() }.first().label
        ActivityScenario.launch<SettingsActivity>(SettingsActivity.forTile(app, 0)).use {
            val rightScreen = hasText(text(R.string.right_screen).replace(' ', '\n'))
            waitFor(hasText(text(R.string.choose_app)))
            compose.onNodeWithContentDescription(text(R.string.back)).performClick()
            waitFor(rightScreen)
            compose.onNode(rightScreen).performClick()
            compose.onNode(hasScrollAction()).performScrollToNode(hasText(text(R.string.all_apps)))
            compose.onNodeWithText(text(R.string.all_apps)).performClick()
            waitFor(hasText(first))

            compose.onNodeWithContentDescription(text(R.string.back)).performClick()

            waitFor(rightScreen and isSelected())
        }
    }

    @Test
    fun openingAnAppLeavesTheSettings() {
        val first = runBlocking { app.installedApps.list() }.first().label
        ActivityScenario.launch<SettingsActivity>(SettingsActivity.forTile(app, 0)).use { scenario ->
            waitFor(hasText(text(R.string.choose_app)))
            compose.onNodeWithContentDescription(text(R.string.back)).performClick()
            waitFor(hasText(text(R.string.all_apps)))
            compose.onNodeWithText(text(R.string.all_apps)).performClick()
            waitFor(hasText(first))
            compose.onAllNodesWithText(first).onFirst().performClick()

            compose.waitUntil(TIMEOUT) { scenario.state == Lifecycle.State.DESTROYED }
        }
        shell("input keyevent KEYCODE_HOME")
    }

    @Test
    fun putsAnAppOnTheTile() {
        val apps = runBlocking { app.installedApps.list() }
        ActivityScenario.launch<SettingsActivity>(SettingsActivity.forTile(app, 4)).use {
            waitFor(hasText(text(R.string.choose_app)))
            compose.onNodeWithText(text(R.string.choose_app)).performClick()
            waitFor(hasText(apps.first().label))
            compose.onAllNodesWithText(apps.first().label).onFirst().performClick()

            waitFor(hasText(text(R.string.clear_tile)))
            assertEquals(apps.first().label, saved().tiles[4].label)
        }
    }

    @Test
    fun putsTheHomeScreenThatCameWithThePhoneOnTheTile() {
        ActivityScenario.launch<SettingsActivity>(SettingsActivity.forTile(app, 4)).use {
            waitFor(hasText(text(R.string.regular_phone)))
            compose.onNodeWithText(text(R.string.regular_phone)).performClick()

            waitFor(hasText(text(R.string.clear_tile)))
            assertEquals(Tile.StockLauncher(text(R.string.regular)), saved().tiles[4])
        }
    }

    @Test
    fun turnsSpeechOff() {
        ActivityScenario.launch<SettingsActivity>(SettingsActivity.locked(app)).use {
            waitFor(showsTheCode)
            compose.codeOnTheScreen().forEach(compose::typeDigit)
            waitFor(hasText(text(R.string.speech)))

            compose.onNodeWithText(text(R.string.speech)).performClick()

            compose.waitUntil(TIMEOUT) { !saved().speechEnabled }
        }
    }

    @Test
    fun keepsTheTileAndTheHalfTypedNameWhenThePhoneTurns() {
        // Digits, because the keyboard of Android 8 puts back a word that a test replaces behind its back.
        app.save(LauncherConfig().withTile(2) { anna.copy(label = "11") })
        ActivityScenario.launch<SettingsActivity>(SettingsActivity.forTile(app, 2)).use { scenario ->
            waitFor(hasText(text(R.string.label)))
            compose.onNodeWithText(text(R.string.label)).performClick()
            compose.onNode(hasSetTextAction()).performTextReplacement("22")

            scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
            waitFor(hasSetTextAction() and hasText("22"))
            assertEquals("11", saved().tiles[2].label)
            compose.onNodeWithText(text(R.string.save)).performClick()

            compose.waitUntil(TIMEOUT) { saved().tiles[2].label == "22" }
        }
    }

    @Test
    fun keepsTheTileOpenedFromTheMenuWhenTheActivityIsLost() {
        app.save(LauncherConfig().withTile(2) { anna })
        ActivityScenario.launch<SettingsActivity>(SettingsActivity.locked(app)).use { scenario ->
            waitFor(showsTheCode)
            compose.codeOnTheScreen().forEach(compose::typeDigit)
            waitFor(hasText(anna.label))
            compose.onNodeWithText(anna.label).performClick()
            waitFor(hasText(text(R.string.clear_tile)))

            scenario.recreate()
            waitFor(hasText(text(R.string.clear_tile)))
            compose.onNodeWithText(text(R.string.clear_tile)).performClick()

            compose.waitUntil(TIMEOUT) { saved().tiles[2] == Tile.Empty }
        }
    }

    /** What a tap on [row] asks Android for. The page of Android itself, [last], does not open. */
    private fun pagesAskedForBy(
        row: Int,
        last: String,
    ): List<String?> {
        val asked = CopyOnWriteArrayList<Intent>()
        val monitor =
            object : ActivityMonitor() {
                override fun onStartActivity(intent: Intent): ActivityResult? {
                    asked += intent
                    return if (intent.action == last) ActivityResult(Activity.RESULT_CANCELED, null) else null
                }
            }
        InstrumentationRegistry.getInstrumentation().addMonitor(monitor)
        try {
            compose.onNodeWithText(text(row)).performClick()
            compose.waitForIdle()
        } finally {
            InstrumentationRegistry.getInstrumentation().removeMonitor(monitor)
        }
        val inATaskOfItsOwn = asked.filter { it.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0 }
        assertEquals("Back would lead to where Android's settings were left", emptyList<Intent>(), inATaskOfItsOwn)
        return asked.map { it.action }
    }

    private fun onTheChecklist(action: () -> Unit) =
        ActivityScenario.launch<SettingsActivity>(SettingsActivity.locked(app)).use {
            waitFor(showsTheCode)
            compose.codeOnTheScreen().forEach(compose::typeDigit)
            waitFor(hasText(text(R.string.finish_setup)))
            compose.onNodeWithText(text(R.string.finish_setup)).performClick()
            action()
        }

    private fun sleepAndWakeUpAtHome(scenario: ActivityScenario<SettingsActivity>) {
        try {
            shell("input keyevent KEYCODE_SLEEP")
            compose.waitUntil(TIMEOUT) { scenario.state == Lifecycle.State.DESTROYED }
        } finally {
            shell("input keyevent KEYCODE_WAKEUP")
            shell("wm dismiss-keyguard")
        }
        waitFor(clock)
    }

    private fun waitFor(matcher: SemanticsMatcher) = compose.waitUntil(TIMEOUT) { compose.isShown(matcher) }

    private fun text(id: Int) = app.getString(id)

    private fun saved() = runBlocking { app.configStore.config.first() }

    private companion object {
        const val TIMEOUT = 10_000L
        val clock = SemanticsMatcher.keyIsDefined(SemanticsActions.OnLongClick)
    }
}
