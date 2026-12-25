package dev.kalugaman.grandtap.settings

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.then
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.kalugaman.grandtap.config.LauncherConfig
import dev.kalugaman.grandtap.home.TileImages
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
        for (row in listOf("Говорить вслух", "Завершить настройку", "Все приложения", "Настройки Android")) {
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
        show(fontScale = 1f, LauncherConfig(setupDone = true)) { opened += it }

        compose.onNode(hasScrollAction()).performScrollToNode(hasText("Проверить телефон"))
        compose.onNodeWithText("Проверить телефон").performClick()

        assertEquals(listOf(Page.CHECKLIST), opened)
    }

    private fun show(
        fontScale: Float,
        config: LauncherConfig = LauncherConfig(),
        onPage: (Page) -> Unit = {},
    ) {
        compose.setContent {
            val phone =
                DeviceConfigurationOverride.ForcedSize(DpSize(360.dp, 640.dp)) then
                    DeviceConfigurationOverride.FontScale(fontScale) then DeviceConfigurationOverride.Locales(LocaleList("ru"))
            DeviceConfigurationOverride(phone) {
                MaterialTheme { MenuPage(config, TileImages(context), MenuActions({}, {}, {}, {}, onPage, {})) }
            }
        }
    }
}
