package dev.kalugaman.grandtap.home

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.then
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.kalugaman.grandtap.config.LauncherConfig
import dev.kalugaman.grandtap.config.Tile
import dev.kalugaman.grandtap.ui.palette
import dev.kalugaman.grandtap.ui.tile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime
import java.util.Locale

/** On a phone 360 dp wide, whatever the emulator is: up to 40 dp is a tap, and from 60 dp on it is a swipe. */
@RunWith(AndroidJUnit4::class)
class SwipeTest {
    @get:Rule
    val compose = createComposeRule()

    private val done = mutableListOf<Any>()
    private var page by mutableStateOf(HomePage.MAIN)
    private var refusesTurns = false
    private var config by mutableStateOf(LauncherConfig(people("M", 6), people("L", 8), people("R", 8), setupDone = true))

    /** Beside the first tile of the main screen, below the row that takes the place of the clock. */
    private val rightTile get() = config.theme.palette.tile(16)

    @Before
    fun show() {
        val images = TileImages(ApplicationProvider.getApplicationContext<Context>()) { null }
        val header = headerState(LocalDateTime.of(2026, 12, 23, 20, 58), Battery(80, false), Locale.US, is24Hour = true)
        val actions =
            HomeActions(
                HeaderActions({ done += "clock" }, { done += "hold" }, { done += "alarm" }, { done += "missed" }),
                onSetUp = {},
                ::turnTo,
            ) { done += it }
        compose.setContent {
            val phone =
                DeviceConfigurationOverride.ForcedSize(DpSize(360.dp, 640.dp)) then DeviceConfigurationOverride.Locales(LocaleList("en"))
            DeviceConfigurationOverride(phone) { HomeScreen(config, page, header, images, actions) }
        }
    }

    @Test
    fun aTremblingTapStaysATap() {
        for (millis in speeds) slide("M2", x = -38, millis = millis)

        assertEnd(HomePage.MAIN, 1, 1, 1)
    }

    /** A weak swipe that ends on the tile where it began must not call. */
    @Test
    fun nothingHappensBetweenATapAndASwipe() {
        for (millis in speeds) for (x in listOf(-44, -56)) slide("M2", x, millis = millis)
        slide("M2", x = -130, y = 130)

        assertEnd(HomePage.MAIN)
    }

    @Test
    fun aLongMovementTurnsThePageWhateverItsSpeedIsAndEveryOneLeadsBack() {
        for (millis in speeds) {
            for (back in listOf(-64, 64)) {
                slide("M2", x = -64, millis = millis)
                assertEquals(HomePage.RIGHT, page)
                slide("R1", back, millis = millis)
                assertEquals(HomePage.MAIN, page)
                slide("M1", x = 64, millis = millis)
                assertEquals(HomePage.LEFT, page)
                slide("L2", back, millis = millis)
                assertEquals(HomePage.MAIN, page)
            }
        }
        assertEnd(HomePage.MAIN)
    }

    @Test
    fun aSwipeOverTheHeaderNeitherSpeaksNorOpensAnything() {
        for (start in listOf("20:58", "No alarm is set")) {
            page = HomePage.MAIN
            compose.waitForIdle()
            slide(start, x = -130, millis = HOLD_MILLIS + 500)

            assertEnd(HomePage.RIGHT)
        }
    }

    /** TeamViewer may tell late or never that the finger has lifted, and the screen would stop halfway. */
    @Test
    fun theScreenTurnsBeforeTheFingerLiftsAndTheRestOfTheMovementDoesNothing() {
        val start = left("M1")

        touch("M2") { glide(x = -64, y = 0, millis = 200) }

        assertEquals(start, left("R1"), 1f)
        assertEnd(HomePage.RIGHT)

        for (x in listOf(-100, 200)) compose.onRoot().performTouchInput { glide(x, y = 0, millis = 200) }
        compose.waitForIdle()

        assertEquals(start, left("R1"), 1f)
        lift()
        assertEnd(HomePage.RIGHT)
    }

    @Test
    fun aSwipeThatGoesBackIsNone() {
        touch("M2") {
            glide(x = -56, y = 0, millis = 200)
            glide(x = 50, y = 0, millis = 200)
            up()
        }

        assertEnd(HomePage.MAIN)
    }

    /** As when it started at the edge, and the phone takes it for "Back". */
    @Test
    fun aSwipeThatThePhoneTakesAwayIsNone() {
        touch("M2") {
            glide(x = -56, y = 0, millis = 200)
            cancel()
        }

        assertEnd(HomePage.MAIN)
    }

    @Test
    fun twoFingersTurnNothing() {
        touch("M2") {
            down(1, center + Offset(0f, 20.dp.toPx()))
            repeat(14) {
                for (finger in 0..1) updatePointerBy(finger, Offset(-10.dp.toPx(), 0f))
                move()
            }
            up(0)
            up(1)
        }

        assertEnd(HomePage.MAIN)
    }

    /** As the thumb that holds the phone does. It must not keep the phone from taking the next tap either. */
    @Test
    fun aSlideWhileAnotherFingerRestsIsNoTapAndTheNextTapCounts() {
        touch("M1") {
            val nextTile = center + Offset(170.dp.toPx(), 0f)
            down(1, nextTile)
            repeat(6) { moveBy(1, Offset(-10.dp.toPx(), 0f)) }
            up(1)
            down(1, nextTile)
            up(1)
            up(0)
        }

        assertEnd(HomePage.MAIN, 1)
    }

    @Test
    fun aSideScreenWithoutTilesDoesNotOpen() {
        config = config.copy(leftTiles = List(8) { Tile.Empty })

        slide("M1", x = 130)

        assertEnd(HomePage.MAIN)
    }

    /** Nothing has moved on the wrong side, so the user goes on to the other one without lifting the finger. */
    @Test
    fun aFingerThatHasFoundNoScreenOnOneSideStillOpensTheOther() {
        config = config.copy(leftTiles = List(8) { Tile.Empty })

        touch("M1") {
            glide(x = 70, y = 0, millis = 200)
            glide(x = -140, y = 0, millis = 200)
            up()
        }

        assertEnd(HomePage.RIGHT)
    }

    /** The user sees that the screen is about to turn. */
    @Test
    fun theScreenGoesWithTheFingerAndTheNextOneComesInBesideIt() {
        val start = left("M1")

        touch("M2") { glide(x = -55, y = 0, millis = 200) }

        assertEquals(start - 30, left("M1"), 1f)
        assertEquals(rightTile, colorAt(x = 350))
        assertEnd(HomePage.MAIN)
    }

    /** A real finger is somewhere else in every frame. */
    @Test
    fun theScreenKeepsUpWithAFingerThatNeverRests() {
        val start = left("M1")
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("M2").performTouchInput { down(center) }

        for (way in 2..58 step 2) {
            compose.onNodeWithText("M2").performTouchInput { moveBy(Offset(-2.dp.toPx(), 0f)) }
            compose.mainClock.advanceTimeByFrame()
            if (way >= 44) assertEquals(start - 2 * (way - 40), left("M1"), 5f)
        }
    }

    /** It moves only once a tap is out of the question, so whoever sees it move knows that nobody will be called. */
    @Test
    fun theScreenStaysWhileTheFingerMayStillTap() {
        val start = left("M1")

        touch("M2") { glide(x = -38, y = 0, millis = 200) }

        assertEquals(start, left("M1"), 1f)
    }

    @Test
    fun theScreenGoesBackAfterAWeakSwipe() {
        val start = left("M1")

        slide("M2", x = -56)

        assertEquals(start, left("M1"), 1f)
        assertEnd(HomePage.MAIN)
    }

    /** Otherwise the next screen would wait behind the edge, and come sliding in when a screen reader opens it at once. */
    @Test
    fun aWeakSwipeBetweenTwoFramesLeavesNothingBehind() {
        val start = left("M1")
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("M2").performTouchInput {
            down(center)
            moveBy(Offset(-56.dp.toPx(), 0f), delayMillis = 0)
            up()
        }
        compose.mainClock.advanceTimeBy(1_000)

        compose.runOnUiThread { page = HomePage.RIGHT }
        repeat(2) { compose.mainClock.advanceTimeByFrame() }

        assertEquals(start, left("R1"), 1f)
    }

    /** The phone refuses a turn that follows another one too soon. The screen slides back, and Back does not wait for that. */
    @Test
    fun backDoesNotWaitForARefusedTurnToSlideBack() {
        page = HomePage.RIGHT
        val start = left("R1")
        refusesTurns = true
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("R2").performTouchInput {
            down(center)
            glide(x = 64, y = 0, millis = 200)
        }
        compose.mainClock.advanceTimeBy(100)
        assertTrue("Still on its way", left("R1") > start + 1)

        compose.runOnUiThread { page = HomePage.MAIN }
        repeat(3) { compose.mainClock.advanceTimeByFrame() }

        assertEquals(start, left("M1"), 1f)
    }

    @Test
    fun theScreenStaysWhereThereIsNoneBesideIt() {
        config = config.copy(leftTiles = List(8) { Tile.Empty })
        val start = left("M1")

        touch("M1") { glide(x = 130, y = 0, millis = 200) }

        assertEquals(start, left("M1"), 1f)
    }

    /** With two fingers no screen turns, so none may look as if it did. */
    @Test
    fun theScreenGoesBackWhenAnotherFingerLands() {
        val start = left("M1")

        touch("M2") {
            glide(x = -56, y = 0, millis = 200)
            down(1, center)
            moveBy(0, Offset(-1f, 0f))
        }

        assertEquals(start, left("M1"), 1f)
    }

    /** A side screen that is on its way out still shows an edge, and a tap on that would call somebody from another screen. */
    @Test
    fun theScreenThatOnlyPassesByTakesNoTaps() {
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("M2").performTouchInput {
            down(center)
            glide(x = -56, y = 0, millis = 200)
        }
        compose.mainClock.advanceTimeBy(200)
        assertEquals("The edge must be there", rightTile, colorAt(x = 350))
        lift()

        compose.onRoot().performTouchInput { click(at(x = 350)) }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()

        assertEnd(HomePage.MAIN)
    }

    /** Whoever uses only six tiles must not lose a tap to a swipe that leads nowhere. */
    @Test
    fun withoutSideScreensATapMaySlideAsFarAsTheTileReaches() {
        config = LauncherConfig(people("M", 6), setupDone = true)

        slide("M2", x = -60)

        assertEnd(HomePage.MAIN, 1)
    }

    /** A screen reader takes swipes for itself. It says the title of a pane that is new. */
    @Test
    fun aScreenReaderSaysTheScreenAndOffersTheOthers() {
        val main = pane("Main screen")
        val offered = main.config[SemanticsActions.CustomActions]
        assertEquals(listOf("Left screen", "Right screen"), offered.map { it.label })

        compose.runOnUiThread { offered.last().action() }
        compose.waitForIdle()

        val right = pane("Right screen")
        assertNotEquals(main.id, right.id)
        val back = right.config[SemanticsActions.CustomActions].single()
        assertEquals("Main screen", back.label)

        compose.runOnUiThread { back.action() }
        compose.waitForIdle()

        pane("Main screen")
    }

    private fun turnTo(next: HomePage): (() -> Unit)? {
        if (refusesTurns) return null
        page = next
        return {}
    }

    private fun people(
        prefix: String,
        count: Int,
    ) = (1..count).map { Tile.Person("$prefix$it", "555 010$it") }

    private fun pane(title: String) =
        compose.onNode(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, title)).fetchSemanticsNode()

    private fun assertEnd(
        at: HomePage,
        vararg tapped: Any,
    ) {
        assertEquals(at, page)
        assertEquals(tapped.toList(), done)
    }

    private fun left(text: String): Float {
        val node = compose.onNodeWithText(text).fetchSemanticsNode()
        return with(node.layoutInfo.density) {
            node.positionInRoot.x
                .toDp()
                .value
        }
    }

    /** Near the top of the row below the clock, above the pictures. */
    private fun colorAt(x: Int): Color {
        val screen = compose.onRoot().captureToImage()
        val place = with(compose.density) { Offset(x.dp.toPx(), BELOW_CLOCK.dp.toPx()) }
        return screen.toPixelMap()[place.x.toInt(), place.y.toInt()]
    }

    private fun TouchInjectionScope.at(x: Int) = Offset(x.dp.toPx(), BELOW_CLOCK.dp.toPx())

    private fun lift() {
        compose.onRoot().performTouchInput { up() }
        if (compose.mainClock.autoAdvance) compose.waitForIdle()
    }

    private fun slide(
        text: String,
        x: Int,
        y: Int = 0,
        millis: Long = 200,
    ) = touch(text) {
        glide(x, y, millis)
        up()
    }

    private fun touch(
        text: String,
        movement: TouchInjectionScope.() -> Unit,
    ) {
        compose.onNode(hasText(text) or hasContentDescription(text)).performTouchInput {
            down(center)
            movement()
        }
        compose.waitForIdle()
    }

    /** `swipe` can neither stop nor go back. */
    private fun TouchInjectionScope.glide(
        x: Int,
        y: Int,
        millis: Long,
    ) {
        val steps = (millis / 10).toInt()
        repeat(steps) { moveBy(Offset(x.dp.toPx() / steps, y.dp.toPx() / steps), delayMillis = 10) }
    }

    private companion object {
        val speeds = listOf(50L, 400L, 2_000L)
        const val BELOW_CLOCK = 190
    }
}
