package dev.kalugaman.grandtap.home

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.then
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.kalugaman.grandtap.config.LauncherConfig
import dev.kalugaman.grandtap.config.ThemeChoice
import dev.kalugaman.grandtap.config.Tile
import dev.kalugaman.grandtap.textLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AllAppsScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val images = TileImages(ApplicationProvider.getApplicationContext<Context>()) { null }
    private val names = listOf("Календарь", "Калькулятор", "Камера", "Samsung Internet", "Мой личный кабинет") + List(35) { "App $it" }
    private val apps = names.map { Tile.App(it, "com.example.gone", it) }
    private val opened = mutableListOf<String>()
    private var phone by mutableStateOf(DpSize(360.dp, 780.dp))
    private var theme by mutableStateOf(ThemeChoice.BLACK)

    @Test
    fun aTapOpensAnyAppOfTheList() {
        show()

        compose.onNodeWithText("Камера").performClick()
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("App 34"))
        compose.onNodeWithText("App 34").performClick()
        compose.onNodeWithText("Домой").performClick()

        assertEquals(listOf("Камера", "App 34", "home"), opened)
    }

    /** By the plan: eight rows, and "Home" stays above them. */
    @Test
    fun showsEightRowsUnderTheWayBack() {
        show()

        val row = height("Камера")
        val list = compose.onNode(hasScrollAction()).getBoundsInRoot().height

        assertEquals(8f, list / row, 0.1f)
        compose.onNode(hasScrollAction()).performTouchInput { swipeUp() }
        compose.onNodeWithText("Календарь").assertDoesNotExist()
        compose.onNodeWithText("Домой").assertIsDisplayed()
    }

    /** The usual 8 dp would take the tap of a trembling finger for the start of a scroll. */
    @Test
    fun aTremblingTapOpensAndALongMovementScrolls() {
        show()

        compose.onNodeWithText("Камера").performTouchInput {
            down(center)
            repeat(4) { moveBy(Offset(0f, 5.dp.toPx())) }
            up()
        }
        compose.onNodeWithText("Камера").performTouchInput {
            down(Offset(centerX, bottom - 5.dp.toPx()))
            repeat(4) { moveBy(Offset(0f, 5.dp.toPx())) }
            up()
        }
        assertEquals(listOf("Камера", "Камера"), opened)

        compose.onNodeWithText("Калькулятор").performTouchInput {
            down(center)
            repeat(20) { moveBy(Offset(0f, -10.dp.toPx())) }
            up()
        }
        assertEquals(listOf("Камера", "Камера"), opened)
        compose.onNodeWithText("Календарь").assertDoesNotExist()
    }

    @Test
    fun aTouchThatStopsTheListOpensNothing() {
        show()
        val list = compose.onNode(hasScrollAction())
        compose.mainClock.autoAdvance = false

        list.performTouchInput { swipeUp(durationMillis = 50) }
        compose.mainClock.advanceTimeBy(100)
        list.performTouchInput { click() }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()

        assertEquals(emptyList<String>(), opened)
    }

    @Test
    fun writesEveryNameWholeAndLarge() {
        show()

        for (size in listOf(DpSize(360.dp, 640.dp), DpSize(412.dp, 915.dp))) {
            for (choice in ThemeChoice.entries) {
                phone = size
                theme = choice
                compose.waitForIdle()
                for (name in listOf("Домой", "Калькулятор", "Samsung\nInternet", "Мой личный\nкабинет")) {
                    val layout = compose.onNodeWithText(name, useUnmergedTree = true).fetchSemanticsNode().textLayout()
                    val letters = (layout.getLineBottom(0) - layout.getLineTop(0)) / layout.layoutInput.density.density
                    assertEquals("$name is cut off on $size", false, layout.hasVisualOverflow)
                    assertTrue("$name is only $letters dp high on $size", letters >= 24)
                }
            }
        }
    }

    @Test
    fun aScreenReaderFindsButtonsAndTheNameOfThePage() {
        show()

        compose.onNodeWithText("Камера").assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        compose.onNode(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "Все приложения")).assertExists()
    }

    private fun height(row: String): Dp = compose.onNodeWithText(row).getBoundsInRoot().height

    private fun show() =
        compose.setContent {
            val override =
                DeviceConfigurationOverride.ForcedSize(phone) then
                    DeviceConfigurationOverride.FontScale(2f) then
                    DeviceConfigurationOverride.Locales(LocaleList("ru"))
            DeviceConfigurationOverride(override) {
                AllAppsScreen(LauncherConfig(theme = theme), apps, images, onHome = { opened += "home" }, onApp = { opened += it.label })
            }
        }
}
