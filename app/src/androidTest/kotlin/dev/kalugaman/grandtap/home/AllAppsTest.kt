package dev.kalugaman.grandtap.home

import android.content.Intent
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.kalugaman.grandtap.R
import dev.kalugaman.grandtap.TestApp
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
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The empty app of the tests is the first of the list. */
@RunWith(AndroidJUnit4::class)
class AllAppsTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    @get:Rule
    val speech = FakeSpeech()

    private val app = ApplicationProvider.getApplicationContext<TestApp>()
    private val tile = hasText("Every app")
    private val first = hasText("0")
    private val mainScreen = app.getString(R.string.main_screen)

    @Before
    fun fillTile() = app.save(LauncherConfig(setupDone = true).withTile(0) { Tile.AllApps("Every app") })

    @After
    fun reset() = app.save(LauncherConfig())

    @Test
    fun opensAnAppOfTheListAndComesBackToTheMainScreen() =
        inTheList { scenario ->
            speech.waitFor(app.getString(R.string.all_apps))

            // Once it is behind the app, the home screen cannot be asked for anything.
            Thread.sleep(QUIET_MILLIS)
            compose.onNode(first).performClick()

            waitInRealTime { scenario.state == Lifecycle.State.CREATED }
            speech.waitFor(app.getString(R.string.opening, "0"))
            pressHome()
            waitInRealTime { compose.isShown(tile) }
            speech.waitFor(mainScreen)
        }

    @Test
    fun everyWayBackLeadsToTheMainScreen() {
        val ways =
            listOf<() -> Unit>(
                { compose.tapUntil(hasText(app.getString(R.string.back_to_home))) { compose.isShown(tile) } },
                { shell("input keyevent KEYCODE_BACK") },
                ::pressHome,
                {
                    try {
                        shell("input keyevent KEYCODE_SLEEP")
                        Thread.sleep(1_500)
                    } finally {
                        shell("input keyevent KEYCODE_WAKEUP")
                        shell("wm dismiss-keyguard")
                    }
                },
            )
        for (back in ways) {
            inTheList {
                back()

                waitInRealTime { compose.isShown(tile) }
            }
        }
    }

    /** Phones for elderly people often have keys. */
    @Test
    fun theKeysOfThePhoneOpenAnAppToo() =
        inTheList { scenario ->
            Thread.sleep(QUIET_MILLIS)
            waitInRealTime {
                if (!compose.isShown(first and isFocused())) shell("input keyevent KEYCODE_DPAD_DOWN")
                compose.waitForIdle()
                compose.isShown(first and isFocused())
            }

            shell("input keyevent KEYCODE_ENTER")

            waitInRealTime { scenario.state == Lifecycle.State.CREATED }
            pressHome()
        }

    @Test
    fun aTapRightAfterTheListAppearedOpensNothing() =
        inTheList {
            compose.onNodeWithText("0").performClick()
            Thread.sleep(500)

            waitInRealTime { compose.isShown(first) && it.state == Lifecycle.State.RESUMED }
        }

    private fun inTheList(action: (ActivityScenario<HomeActivity>) -> Unit) =
        ActivityScenario.launch(HomeActivity::class.java).use {
            compose.tapUntil(tile) { compose.isShown(first) }
            action(it)
        }

    private fun pressHome() {
        shell("am start -W -a ${Intent.ACTION_MAIN} -c ${Intent.CATEGORY_HOME} -n ${app.packageName}/${HomeActivity::class.java.name}")
    }
}
