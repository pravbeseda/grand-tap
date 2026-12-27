package dev.kalugaman.grandtap.settings

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.then
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.kalugaman.grandtap.config.LauncherConfig
import dev.kalugaman.grandtap.home.HomePage
import dev.kalugaman.grandtap.home.TileImages
import dev.kalugaman.grandtap.textLayout
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MenuPageTest {
    @get:Rule
    val compose = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun aSmallPhoneShowsTheWayBackAndTheEndOfTheSetupWithoutScrolling() {
        show(fontScale = 1f)

        compose.onNodeWithText("Чтобы вернуться сюда", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Завершить настройку").assertIsDisplayed()
    }

    @Test
    fun everythingCanBeReachedWithTheLargestSystemFont() {
        show(fontScale = 2f)

        compose.onNodeWithText("Чтобы вернуться сюда", substring = true).assertIsDisplayed()
        for (row in listOf("Говорить вслух", "Завершить настройку", "Лончер по умолчанию", "Настройки Android", "Сбросить плитки")) {
            compose.onNode(hasScrollAction()).performScrollToNode(hasText(row))
            compose.onNodeWithText(row).assertIsDisplayed()
        }
    }

    @Test
    fun aScreenReaderCallsASwitchASwitch() {
        show(fontScale = 1f)

        compose.onNodeWithText("Говорить вслух").assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
    }

    @Test
    fun aScreenReaderSaysWhichPageHasOpened() {
        show(fontScale = 1f)

        compose.onNode(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "Настройки")).assertExists()
    }

    @Test
    fun leadsBackToTheChecklistAfterTheSetup() {
        val opened = mutableListOf<Page>()
        show(fontScale = 1f, LauncherConfig(setupDone = true), onPage = { opened += it })

        compose.onNode(hasScrollAction()).performScrollToNode(hasText("Проверить телефон"))
        compose.onNodeWithText("Проверить телефон").performClick()

        assertEquals(listOf(Page.CHECKLIST), opened)
    }

    @Test
    fun leadsToTheChoiceOfTheLauncherAndToTheSettingsOfAndroid() {
        val opened = mutableListOf<String?>()
        show(fontScale = 1f, onOpen = { pages -> opened += pages.map { it.action } })

        for (row in listOf("Лончер по умолчанию", "Настройки Android")) {
            compose.onNode(hasScrollAction()).performScrollToNode(hasText(row))
            compose.onNodeWithText(row).performClick()
        }

        assertEquals(listOf(Settings.ACTION_HOME_SETTINGS, Settings.ACTION_SETTINGS), opened)
    }

    @Test
    fun theTabsLeadToTheTilesOfTheOtherScreensAndSayHowTheseOpen() {
        val tapped = mutableListOf<Int>()
        show(fontScale = 1f, onTile = { tapped += it })
        compose.onNodeWithText("Главный\nэкран").assertIsSelected()
        compose.onNodeWithText("Обратно ведёт", substring = true).assertDoesNotExist()

        for (screen in listOf("Правый\nэкран", "Главный\nэкран", "Левый\nэкран")) {
            compose.onNodeWithText(screen).performClick().assertIsSelected()
            compose.onAllNodesWithContentDescription("Добавить")[2].performClick()
        }

        assertEquals(listOf(16, 2, 8), tapped)
        compose.onNodeWithText("Обратно ведёт", substring = true).assertIsDisplayed()
    }

    @Test
    fun theNamesOfTheScreensAreWholeWithTheLargestSystemFont() {
        show(fontScale = 2f)

        for (screen in listOf("Левый\nэкран", "Главный\nэкран", "Правый\nэкран")) {
            val layout = compose.onNodeWithText(screen, useUnmergedTree = true).fetchSemanticsNode().textLayout()
            assertEquals("$screen is cut off", false, layout.hasVisualOverflow)
            assertEquals("$screen has a broken word", screen.lines(), layout.lines())
        }
    }

    private fun TextLayoutResult.lines() =
        List(lineCount) { layoutInput.text.substring(getLineStart(it), getLineEnd(it, visibleEnd = true)).trim() }

    private fun show(
        fontScale: Float,
        config: LauncherConfig = LauncherConfig(),
        onTile: (Int) -> Unit = {},
        onPage: (Page) -> Unit = {},
        onOpen: (List<Intent>) -> Unit = {},
    ) {
        compose.setContent {
            val phone =
                DeviceConfigurationOverride.ForcedSize(DpSize(360.dp, 640.dp)) then
                    DeviceConfigurationOverride.FontScale(fontScale) then DeviceConfigurationOverride.Locales(LocaleList("ru"))
            DeviceConfigurationOverride(phone) {
                var shown by remember { mutableStateOf(HomePage.MAIN) }
                val images = remember { TileImages(context) { null } }
                MaterialTheme { MenuPage(config, shown, images, { shown = it }, MenuActions(onTile, {}, {}, {}, onPage, onOpen)) }
            }
        }
    }
}
