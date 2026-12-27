package dev.kalugaman.grandtap.home

import android.app.Activity
import android.app.Instrumentation.ActivityMonitor
import android.app.Instrumentation.ActivityResult
import android.content.Intent
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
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
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CopyOnWriteArrayList

/** Somebody in a bank wants to help with the phone and asks for its usual home screen. */
@RunWith(AndroidJUnit4::class)
class RegularPhoneTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    @get:Rule
    val speech = FakeSpeech()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = ApplicationProvider.getApplicationContext<TestApp>()
    private val tile = hasText("Bank")
    private val open = hasText(app.getString(R.string.open))
    private val question = app.getString(R.string.open_regular_phone).replace('\n', ' ')

    /** The packages whose home screen was opened. It does not open then, so that this one stays in front. */
    private val opened = CopyOnWriteArrayList<String>()
    private var isHeldBack = true
    private val monitor =
        object : ActivityMonitor() {
            override fun onStartActivity(intent: Intent): ActivityResult? {
                val other = intent.component?.packageName?.takeIf { it != app.packageName && intent.hasCategory(Intent.CATEGORY_HOME) }
                if (other == null) return null
                opened += other
                return if (isHeldBack) ActivityResult(Activity.RESULT_CANCELED, null) else null
            }
        }

    @Before
    fun fillTile() {
        instrumentation.addMonitor(monitor)
        app.save(LauncherConfig(setupDone = true).withTile(0) { Tile.StockLauncher("Bank") })
    }

    @After
    fun reset() {
        instrumentation.removeMonitor(monitor)
        app.stockLauncher.close()
        app.save(LauncherConfig())
    }

    @Test
    fun asksBeforeItOpensTheHomeScreenThatCameWithThePhone() =
        onTheHomeScreen {
            compose.tapUntil(tile) { compose.isShown(open) }
            speech.waitFor(question)
            assertEquals(emptyList<String>(), opened)

            openIt()

            assertEquals(true, "package:${opened.single()}" in shell("pm list packages -s").lines())
            speech.waitFor(app.getString(R.string.opening, app.getString(R.string.regular_phone)))
            waitInRealTime { compose.isShown(tile) }
        }

    @Test
    fun closingTheQuestionLeadsToTheMainScreen() {
        app.save(
            LauncherConfig(setupDone = true).withTile(1) { Tile.Person("Anna", "555 0100") }.withTile(14) { Tile.StockLauncher("Bank") },
        )
        onTheHomeScreen {
            waitInRealTime {
                if (compose.isShown(hasText("Anna"))) compose.onRoot().performTouchInput { swipeLeft() }
                compose.waitForIdle()
                compose.isShown(tile)
            }
            compose.tapUntil(tile) { compose.isShown(open) }

            compose.tapUntil(hasText(app.getString(R.string.close))) { !compose.isShown(open) }

            waitInRealTime { compose.isShown(hasText("Anna")) }
            speech.waitFor("${app.getString(R.string.closed)}. ${app.getString(R.string.main_screen)}")
            assertEquals(emptyList<String>(), opened)
        }
    }

    @Test
    fun theHomeButtonLeadsThereUntilThePhoneFallsAsleep() =
        onTheHomeScreen {
            pressHome()
            assertEquals(0, opened.size)

            openIt()
            pressHome()
            waitInRealTime { opened.size == 2 }
            pressHome()
            waitInRealTime { opened.size == 3 }

            // Android 17 tells of the sleep half a second late.
            sleepAndWakeUp { Thread.sleep(1_500) }
            pressHome()
            assertEquals(3, opened.size)
        }

    @Test
    fun theIconOfThisAppLeadsBackForGood() =
        onTheHomeScreen {
            openIt()

            shell("am start -W -a ${Intent.ACTION_MAIN} -c ${Intent.CATEGORY_LAUNCHER} -n $home")
            pressHome()

            assertEquals(1, opened.size)
        }

    @Test
    fun saysWhenThePhoneHasNoOtherHomeScreen() {
        val gone = Cover.Notice(app.getString(R.string.app_not_found))
        app.hasStockLauncher = false
        try {
            onTheHomeScreen {
                compose.tapUntil(tile) { compose.isShown(open) }
                compose.tapUntil(open) { compose.isShown(hasContentDescription(gone.phrase)) }
                speech.waitFor(gone.phrase)
            }
        } finally {
            app.hasStockLauncher = true
        }
    }

    /** With the real one in front. */
    @Test
    fun afterASleepOnlyTheHomeButtonLeadsToTheTiles() {
        isHeldBack = false
        onTheHomeScreen { scenario ->
            openIt()
            waitInRealTime { scenario.state == Lifecycle.State.CREATED }

            sleepAndWakeUp { Thread.sleep(1_500) }
            assertEquals(Lifecycle.State.CREATED, scenario.state)

            pressHome()
            waitInRealTime { scenario.state == Lifecycle.State.RESUMED }
            waitInRealTime { compose.isShown(tile) }
        }
    }

    private fun onTheHomeScreen(action: (ActivityScenario<HomeActivity>) -> Unit) =
        ActivityScenario.launch(HomeActivity::class.java).use {
            waitInRealTime { compose.isShown(tile) || compose.isShown(hasText("Anna")) }
            action(it)
        }

    private fun openIt() {
        val before = opened.size
        if (!compose.isShown(open)) compose.tapUntil(tile) { compose.isShown(open) }
        waitInRealTime {
            if (compose.isShown(open)) compose.onNodeWithText(app.getString(R.string.open)).performClick()
            opened.size > before
        }
    }

    /** As the phone does it when this app is its home screen. */
    private fun pressHome() {
        shell("am start -W -a ${Intent.ACTION_MAIN} -c ${Intent.CATEGORY_HOME} -n $home")
        instrumentation.waitForIdleSync()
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

    private val home get() = "${app.packageName}/${HomeActivity::class.java.name}"
}
