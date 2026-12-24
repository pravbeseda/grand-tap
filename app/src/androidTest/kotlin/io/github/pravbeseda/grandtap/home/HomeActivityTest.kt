package io.github.pravbeseda.grandtap.home

import android.app.UiAutomation
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.Settings
import android.text.format.DateFormat
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.pravbeseda.grandtap.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class HomeActivityTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
    private val add = context.getString(R.string.add_tile)
    private val chargePhone = context.getString(R.string.charge_phone)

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
                compose.waitUntil(TIMEOUT) { compose.onAllNodesWithText("80%").fetchSemanticsNodes().isNotEmpty() }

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
    fun asksForNoNetworkAccess() {
        val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)

        assertFalse("android.permission.INTERNET" in info.requestedPermissions.orEmpty())
    }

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

    private fun shell(command: String): String =
        ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand(command)).use { it.readBytes().decodeToString() }

    private companion object {
        const val TIMEOUT = 5_000L
    }
}
