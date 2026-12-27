package dev.kalugaman.grandtap.home

import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.then
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.kalugaman.grandtap.R
import dev.kalugaman.grandtap.config.LauncherConfig
import dev.kalugaman.grandtap.config.Tile
import dev.kalugaman.grandtap.config.withTile
import dev.kalugaman.grandtap.textLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class CoverScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val images = TileImages(context) { null }
    private val anna = Tile.Person("Anna", "555 0100")
    private val countdown = countdown(anna)
    private val ended = mutableListOf<Cover>()
    private var touches = 0
    private var config = LauncherConfig()
    private var shown by mutableStateOf(Shown(countdown))

    private data class Shown(
        val cover: Cover,
        val language: String = "en",
        val phone: DpSize = DpSize(412.dp, 915.dp),
    )

    @Test
    fun everyCoverEndsOnceAndGetsAllOfItsTime() {
        show()
        pass(3_500)
        val next = countdown(anna)
        shown = Shown(next)
        pass(3_900)
        assertEquals(emptyList<Cover>(), ended)

        pass(10_000)

        assertEquals(listOf<Cover>(next), ended)
    }

    /** Yellow, blue and green are the tiles at the top left of the main, the left and the right screen. */
    @Test
    fun theCountdownHasTheColourOfTheTile() {
        val boris = Tile.Person("Boris", "555 0101")
        val clara = Tile.Person("Clara", "555 0102")
        config = LauncherConfig().withTile(0) { anna }.withTile(6) { boris }.withTile(12) { clara }
        show()

        for ((person, color) in listOf(anna to 0xFFFFD60A, boris to 0xFF5CD6FF, clara to 0xFF6EE77A)) {
            shown = Shown(countdown(person))
            pass(100)
            val screen = compose.onRoot().captureToImage().toPixelMap()

            assertEquals(person.label, Color(color), screen[screen.width / 20, screen.height / 3])
        }
    }

    /** Waiting for the finger to lift would let the call through under a finger that stays. */
    @Test
    fun aFingerCancelsWhenItLandsAlsoNextToAnotherOne() {
        show()

        compose.onRoot().performTouchInput { down(0, center) }
        pass(100)
        assertEquals(1, touches)

        compose.onRoot().performTouchInput { down(1, topLeft) }
        pass(100)
        assertEquals(2, touches)
    }

    @Test
    fun onlyACountdownReactsToTouches() {
        show()
        for (other in listOf(Cover.Placed(anna), Cover.Notice("App not found"))) {
            shown = Shown(other)
            pass(100)

            compose.onRoot().performTouchInput { down(center) }
            pass(100)
            compose.onRoot().performTouchInput { up() }
        }

        assertEquals(0, touches)
    }

    /** A screen reader reads what gets the focus, so a notice has to be a new place and not the old one with another text. */
    @Test
    fun tellsAScreenReaderWhoIsCalledAndHowToStopItAndWhatWentWrong() {
        show()
        val calling = compose.onNodeWithContentDescription("Calling: Anna. Cancel").assertIsFocused()
        val place = calling.fetchSemanticsNode().id
        calling.performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(1, touches)

        shown = Shown(Cover.Notice("Cannot call"))
        pass(100)

        val notice = compose.onNodeWithContentDescription("Cannot call").assertIsFocused()
        assertNotEquals(place, notice.fetchSemanticsNode().id)
    }

    @Test
    fun writesEveryTextLargeAndWhole() {
        show()
        val phones = listOf(DpSize(360.dp, 640.dp), DpSize(412.dp, 915.dp))
        val cases =
            phones.flatMap { phone ->
                listOf("en", "ru").flatMap { language -> covers(language).map { Shown(it, language, phone) } }
            }

        for (case in cases) {
            shown = case
            pass(100)
            val layouts = compose.onAllNodes(isText, useUnmergedTree = true).fetchSemanticsNodes().map { it.textLayout() }
            assertEquals("$case", if (case.cover is Cover.Countdown) 2 else 1, layouts.size)
            for (layout in layouts) {
                val letters = (layout.getLineBottom(0) - layout.getLineTop(0)) / layout.layoutInput.density.density
                assertEquals("${layout.layoutInput.text} is cut off in $case", false, layout.hasVisualOverflow)
                assertTrue("${layout.layoutInput.text} is only $letters dp high in $case", letters >= 44)
            }
        }
    }

    @Test
    fun keepsTheNameButNotTheWayBackOnceTheCallIsPlaced() {
        show()

        shown = Shown(Cover.Placed(anna))
        pass(100)

        assertEquals(1, compose.onAllNodes(hasText("Anna"), useUnmergedTree = true).fetchSemanticsNodes().size)
        assertEquals(0, compose.onAllNodes(hasText("Cancel"), useUnmergedTree = true).fetchSemanticsNodes().size)
        assertEquals(0, compose.onAllNodes(hasContentDescription("Cancel", substring = true)).fetchSemanticsNodes().size)
    }

    private fun countdown(person: Tile.Person) = Cover.Countdown(person, "Calling: ${person.label}", timeToCancel = 3_000)

    private fun covers(language: String): List<Cover> {
        val phone = context.createConfigurationContext(Configuration().apply { setLocale(Locale.forLanguageTag(language)) })
        val notices =
            listOf(R.string.app_not_found, R.string.cannot_call, R.string.cannot_close, R.string.phone_busy)
                .map { Cover.Notice(phone.getString(it)) }
        return listOf("Аня", "Александра", "Александра Константинова").map { countdown(Tile.Person(it, "555 0100")) } + notices
    }

    /** The clock of the test stands still in between, so that no cover ends by itself. */
    private fun pass(millis: Long) = compose.mainClock.advanceTimeBy(millis)

    private fun show() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            val phone =
                DeviceConfigurationOverride.ForcedSize(shown.phone) then
                    DeviceConfigurationOverride.FontScale(2f) then
                    DeviceConfigurationOverride.Locales(LocaleList(shown.language))
            DeviceConfigurationOverride(phone) {
                CoverScreen(shown.cover, config, images, onCancel = { touches++ }, onTimeUp = { ended += it })
            }
        }
        pass(100)
    }

    private companion object {
        val isText = SemanticsMatcher.keyIsDefined(SemanticsProperties.Text)
    }
}
