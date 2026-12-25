package dev.kalugaman.grandtap.home

import android.app.UiAutomation
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import android.text.format.DateFormat
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.kalugaman.grandtap.GrandTapApp
import dev.kalugaman.grandtap.R
import dev.kalugaman.grandtap.config.LauncherConfig
import dev.kalugaman.grandtap.isShown
import dev.kalugaman.grandtap.shell
import dev.kalugaman.grandtap.speech.FakeSpeech
import dev.kalugaman.grandtap.waitInRealTime
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class HomeActivityTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    /** Keeps the engine of the phone out of it. */
    @get:Rule
    val speech = FakeSpeech()

    private val context = ApplicationProvider.getApplicationContext<GrandTapApp>()
    private val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
    private val add = context.getString(R.string.add_tile)
    private val chargePhone = context.getString(R.string.charge_phone)

    @Before
    fun startWithEmptyTiles() {
        runBlocking { context.configStore.update { LauncherConfig() } }
    }

    @Test
    fun opensAsAHomeScreen() {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setPackage(context.packageName)

        ActivityScenario.launch<HomeActivity>(home).use { scenario ->
            assertEquals(Lifecycle.State.RESUMED, scenario.state)
        }
    }

    @Test
    fun showsTheRealTimeAndSixTilesToFill() {
        val before = clock()

        ActivityScenario.launch(HomeActivity::class.java).use {
            compose.waitUntil(TIMEOUT) { compose.onAllNodesWithContentDescription(add).fetchSemanticsNodes().size == 6 }

            val possible = hasText(before) or hasText(clock())
            assertEquals(1, compose.onAllNodes(possible).fetchSemanticsNodes().size)
        }
    }

    @Test
    fun asksForTheChargerAsSoonAsTheBatteryRunsLow() {
        shell("dumpsys battery unplug")
        shell("dumpsys battery set level 80")
        try {
            ActivityScenario.launch(HomeActivity::class.java).use {
                val level = context.getString(R.string.battery_level, 80)
                compose.waitUntil(TIMEOUT) { compose.onAllNodesWithContentDescription(level).fetchSemanticsNodes().isNotEmpty() }

                shell("dumpsys battery set level 15")

                compose.waitUntil(TIMEOUT) { compose.onAllNodesWithText(chargePhone).fetchSemanticsNodes().isNotEmpty() }
            }
        } finally {
            shell("dumpsys battery reset")
        }
    }

    @Test
    fun backLeavesTheHomeScreenWhereItIs() {
        ActivityScenario.launch(HomeActivity::class.java).use { scenario ->
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }

            assertEquals(Lifecycle.State.RESUMED, scenario.state)
        }
    }

    /** On Android 8 they would turn down the ringer instead. */
    @Test
    fun theVolumeKeysChangeHowLoudTheAppSpeaks() {
        ActivityScenario.launch(HomeActivity::class.java).use { scenario ->
            scenario.onActivity { assertEquals(AudioManager.STREAM_MUSIC, it.volumeControlStream) }
        }
    }

    @Test
    fun staysUprightWhenThePhoneIsTurned() {
        automation.setRotation(UiAutomation.ROTATION_FREEZE_90)
        try {
            ActivityScenario.launch(HomeActivity::class.java).use { scenario ->
                compose.waitUntil(TIMEOUT) { orientation(scenario) == Configuration.ORIENTATION_PORTRAIT }
            }
        } finally {
            automation.setRotation(UiAutomation.ROTATION_UNFREEZE)
        }
    }

    @Test
    fun hidesTheStatusBar() {
        ActivityScenario.launch(HomeActivity::class.java).use { scenario ->
            compose.waitUntil(TIMEOUT) { statusBarIsHidden(scenario) }
        }
    }

    @Test
    fun keepsTheStatusBarHiddenAfterAVisitToAnotherApp() {
        val settings = Intent(Settings.ACTION_SETTINGS)
        assumeTrue("This image has neither a Settings app nor a status bar", settings.resolveActivity(context.packageManager) != null)

        ActivityScenario.launch(HomeActivity::class.java).use { scenario ->
            shell("am start -W -a ${settings.action}")
            compose.waitUntil(TIMEOUT) { scenario.state == Lifecycle.State.CREATED }

            shell("am start -W -n ${context.packageName}/${HomeActivity::class.java.name}")

            compose.waitUntil(TIMEOUT) { scenario.state == Lifecycle.State.RESUMED }
            compose.waitUntil(TIMEOUT) { statusBarIsHidden(scenario) }
        }
    }

    @Test
    fun aShortPressOnTheClockOpensNothing() {
        ActivityScenario.launch(HomeActivity::class.java).use { scenario ->
            compose.waitUntil(TIMEOUT) { compose.onAllNodes(holdable).fetchSemanticsNodes().isNotEmpty() }

            compose.onNode(holdable).performTouchInput {
                down(center)
                advanceEventTime(HOLD_MILLIS - 100)
                up()
            }

            Thread.sleep(OPENING)
            assertEquals(Lifecycle.State.RESUMED, scenario.state)
        }
    }

    @Test
    fun aTremblingTapOnAnEmptyTileOpensSettingsOnce() {
        ActivityScenario.launch(HomeActivity::class.java).use { scenario ->
            // Not after a fixed time: a phone that turns shows the screen twice, and each time the first second ignores taps.
            waitInRealTime {
                if (compose.isShown(hasContentDescription(add))) {
                    compose.onAllNodesWithContentDescription(add)[0].performTouchInput {
                        click()
                        advanceEventTime(120)
                        click()
                    }
                }
                compose.waitForIdle()
                compose.isShown(hasText(context.getString(R.string.choose_app)))
            }
            Thread.sleep(OPENING)
            shell("input keyevent KEYCODE_BACK")
            waitForText(R.string.finish_setup)
            shell("input keyevent KEYCODE_BACK")
            compose.waitUntil(TIMEOUT) { scenario.state == Lifecycle.State.RESUMED }
        }
    }

    @Test
    fun asksForNoNetworkAccess() {
        val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)

        assertFalse("android.permission.INTERNET" in info.requestedPermissions.orEmpty())
    }

    @Test
    fun aTapRightAfterTheHomeScreenAppearedIsIgnored() {
        ActivityScenario.launch(HomeActivity::class.java).use { scenario ->
            compose.waitUntil(TIMEOUT) { compose.onAllNodesWithContentDescription(add).fetchSemanticsNodes().size == 6 }
            scenario.moveToState(Lifecycle.State.STARTED).moveToState(Lifecycle.State.RESUMED)

            compose.onAllNodesWithContentDescription(add)[0].performClick()

            Thread.sleep(OPENING)
            assertEquals(Lifecycle.State.RESUMED, scenario.state)
        }
    }

    private fun waitForText(id: Int) =
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithText(context.getString(id)).fetchSemanticsNodes().isNotEmpty() }

    private fun clock() = headerState(LocalDateTime.now(), null, Locale.getDefault(), DateFormat.is24HourFormat(context)).time

    private fun orientation(scenario: ActivityScenario<HomeActivity>): Int {
        var orientation = Configuration.ORIENTATION_UNDEFINED
        scenario.onActivity { orientation = it.resources.configuration.orientation }
        return orientation
    }

    private fun statusBarIsHidden(scenario: ActivityScenario<HomeActivity>): Boolean {
        // Before Android 11 the insets keep reporting a hidden status bar.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return "mTopIsFullscreen=true" in shell("dumpsys window policy")

        var hidden = false
        scenario.onActivity {
            hidden = ViewCompat.getRootWindowInsets(it.window.decorView)?.isVisible(WindowInsetsCompat.Type.statusBars()) == false
        }
        return hidden
    }

    private companion object {
        const val TIMEOUT = 5_000L

        /** Long enough for another screen to appear if there was one coming. */
        const val OPENING = 1_000L
        val holdable = SemanticsMatcher.keyIsDefined(SemanticsActions.OnLongClick)
    }
}
