package dev.kalugaman.grandtap.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.then
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.kalugaman.grandtap.call.MissedCall
import dev.kalugaman.grandtap.config.LauncherConfig
import dev.kalugaman.grandtap.config.ThemeChoice
import dev.kalugaman.grandtap.config.Tile
import dev.kalugaman.grandtap.config.withTile
import dev.kalugaman.grandtap.textLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class QuestionScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val tapped = mutableListOf<String>()
    private var shown by mutableStateOf(Shown(missed("Аня", "Сегодня", "14:35")))

    private data class Shown(
        val question: Cover.Question,
        val language: String = "ru",
        val phone: DpSize = DpSize(412.dp, 915.dp),
        val theme: ThemeChoice = ThemeChoice.BLACK,
        val config: LauncherConfig = LauncherConfig(),
    )

    @Test
    fun asksWhatToDoAboutTheCall() {
        show()

        compose.onNodeWithText("Перезвонить").performClick()
        compose.onNodeWithText("Закрыть").performClick()

        assertEquals(listOf("call back", "close"), tapped)
    }

    /** Who has learned to swipe may try to get away with it. */
    @Test
    fun aSwipeNeitherCallsNorCloses() {
        show()
        val swipe = { for (button in listOf("Перезвонить", "Закрыть")) compose.onNodeWithText(button).performTouchInput { swipeLeft() } }

        shown = shown.copy(config = LauncherConfig().withTile(6) { Tile.Person("Борис", "555 0102") })
        swipe()
        assertEquals(emptyList<String>(), tapped)

        // Without side screens a long slide is still a tap, as on the tiles.
        shown = shown.copy(config = LauncherConfig())
        swipe()
        assertEquals(listOf("call back", "close"), tapped)
    }

    @Test
    fun asksWhetherToOpenTheStockLauncher() {
        shown = shown.copy(question = leaving)
        show()

        compose.onNodeWithContentDescription("Открыть обычный телефон? Чтобы вернуться, погасите экран.").assertIsFocused()
        compose.onNodeWithText("Открыть", useUnmergedTree = false).assertExists()
        compose.onNodeWithText("Закрыть").assertExists()
    }

    /** It reads what gets the focus: who called and when, and then finds two buttons. */
    @Test
    fun tellsAScreenReaderWhoCalledAndWhen() {
        show()

        compose.onNodeWithContentDescription("Пропущенный звонок: Аня. Сегодня, 14:35").assertIsFocused()
        for (button in listOf("Перезвонить", "Закрыть")) {
            compose.onNodeWithText(button).assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        }
    }

    @Test
    fun callingBackIsGreenAndClosingIsGrey() {
        show()
        val cases =
            mapOf(
                ThemeChoice.BLACK to listOf(Color(0xFF6EE77A), Color(0xFFBDBDBD)),
                ThemeChoice.WHITE to listOf(Color(0xFF0B5A2A), Color(0xFF4A4A4A)),
            )

        for ((theme, colors) in cases) {
            shown = shown.copy(theme = theme)
            compose.waitForIdle()
            val pixels = compose.onRoot().captureToImage().toPixelMap()
            val seen =
                listOf("Перезвонить", "Закрыть").map { button ->
                    val place = compose.onNodeWithText(button).fetchSemanticsNode().boundsInRoot
                    pixels[place.center.x.toInt(), place.top.toInt() + 4]
                }

            assertEquals("$theme", colors, seen)
        }
    }

    /** No smaller than the longest weekday, which is the smallest text of the home screen. */
    @Test
    fun writesEveryTextLargeAndWhole() {
        show()
        val questions =
            listOf(
                "ru" to leaving,
                "en" to Cover.Leaving("Open the regular phone?", listOf("Open the", "regular", "phone?")),
                "ru" to missed("Аня", "Сегодня", "14:35"),
                "ru" to missed("Анна Сергеевна Константинова", "Вчера", "09:05"),
                "en" to missed("Doctor Johnson", "Yesterday", "12:35 PM"),
            )

        for (phone in listOf(DpSize(360.dp, 640.dp), DpSize(412.dp, 915.dp))) {
            for ((language, question) in questions) {
                shown = Shown(question, language, phone)
                compose.waitForIdle()
                val layouts = compose.onAllNodes(isText, useUnmergedTree = true).fetchSemanticsNodes().map { it.textLayout() }
                assertEquals("$shown", 5, layouts.size)
                for (layout in layouts) {
                    val letters = (layout.getLineBottom(0) - layout.getLineTop(0)) / layout.layoutInput.density.density
                    assertEquals("${layout.layoutInput.text} is cut off in $shown", false, layout.hasVisualOverflow)
                    assertTrue("${layout.layoutInput.text} is only $letters dp high in $shown", letters >= 38)
                }
            }
        }
    }

    private fun missed(
        name: String,
        day: String,
        time: String,
    ) = Cover.Missed(MissedCall(Tile.Person(name, "555 0101"), 0), "Пропущенный звонок: $name. $day, $time", day, time)

    private fun show() {
        compose.setContent {
            val phone =
                DeviceConfigurationOverride.ForcedSize(shown.phone) then
                    DeviceConfigurationOverride.FontScale(2f) then
                    DeviceConfigurationOverride.Locales(LocaleList(shown.language))
            DeviceConfigurationOverride(phone) {
                QuestionScreen(
                    shown.question,
                    shown.config.copy(theme = shown.theme),
                    onGoOn = { tapped += "call back" },
                    onClose = { tapped += "close" },
                    onTimeUp = {},
                )
            }
        }
    }

    private companion object {
        val leaving =
            Cover.Leaving("Открыть обычный телефон? Чтобы вернуться, погасите экран.", listOf("Открыть", "обычный", "телефон?"))
        val isText = SemanticsMatcher.keyIsDefined(SemanticsProperties.Text)
    }
}
