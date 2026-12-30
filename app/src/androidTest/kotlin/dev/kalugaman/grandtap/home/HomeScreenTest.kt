package dev.kalugaman.grandtap.home

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.then
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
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
import java.time.LocalDateTime
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class HomeScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val images = TileImages(ApplicationProvider.getApplicationContext<Context>()) { null }
    private val names = listOf("Аня", "Миша", "Лена", "Врач", "Камера", "Радио")
    private val filled = LauncherConfig(tiles = names.map { Tile.Person(it, "555 0100") }, setupDone = true)

    private val alexandra = Tile.Person("Александра Константинова", "555 0110")

    private val tapped = mutableListOf<Int>()
    private var missedTaps = 0
    private var setUps = 0
    private var clockTaps = 0
    private var alarmTaps = 0
    private var holds = 0
    private var shown by mutableStateOf(Shown())

    private data class Shown(
        val config: LauncherConfig = LauncherConfig(),
        val language: String = "en",
        val size: DpSize = DpSize(412.dp, 915.dp),
        val battery: Battery = Battery(percent = 100, charging = false),
        val now: LocalDateTime = LocalDateTime.of(2026, 12, 23, 20, 58),
        val alarm: LocalDateTime? = LocalDateTime.of(2026, 12, 24, 7, 30),
        val missed: Tile.Person? = null,
        val page: HomePage = HomePage.MAIN,
    )

    @Test
    fun showsTheClockTheNextAlarmTheBatteryAndSixTiles() {
        show(Shown(filled, language = "ru"))

        for (text in names + listOf("20:58", "7:30", "100%")) {
            compose.onNodeWithText(text, useUnmergedTree = true).assertIsDisplayed()
        }
        alarm("Будильник завтра в 7:30").assertIsDisplayed()
    }

    @Test
    fun offersToSetAnAlarmWhileThereIsNone() {
        show(Shown(filled, language = "ru", alarm = null))

        compose.onNodeWithText("Установить", useUnmergedTree = true).assertIsDisplayed()
        alarm("Будильник не установлен").performClick()

        compose.runOnIdle { assertEquals(1 to 0, alarmTaps to clockTaps) }
    }

    @Test
    fun aScreenReaderSaysTheBatteryOnce() {
        show(Shown(filled, language = "ru"))

        val battery = compose.onNodeWithContentDescription("Заряд 100%").fetchSemanticsNode()

        assertEquals(false, SemanticsProperties.Text in battery.config)
    }

    @Test
    fun showsALightningBetweenTheBatteryAndItsLevelWhileThePhoneIsOnTheCharger() {
        for (theme in ThemeChoice.entries) {
            val shown = Shown(filled.copy(theme = theme), "ru", battery = Battery(80, charging = false))
            show(shown)
            assertEquals("$theme", false, somethingIsBetweenTheBatteryAnd("80%"))

            show(shown.copy(battery = Battery(80, charging = true)))
            assertEquals("$theme", true, somethingIsBetweenTheBatteryAnd("80%"))
            compose.onNodeWithContentDescription("Заряд 80%. Телефон на зарядке").assertIsDisplayed()
        }
    }

    @Test
    fun fitsEveryTextOnSmallAndLargePhonesWithTheLargestSystemFont() {
        val farAway = LocalDateTime.of(2027, 9, 20, 22, 50)
        val cases =
            listOf(DpSize(360.dp, 640.dp), DpSize(412.dp, 915.dp)).flatMap { size ->
                ThemeChoice.entries.flatMap { theme ->
                    listOf(Battery(100, charging = false), Battery(100, charging = true), Battery(5, charging = false)).flatMap { battery ->
                        listOf(
                            Shown(filled.copy(theme = theme), "ru", size, battery, alarm = null),
                            Shown(filled.copy(theme = theme), "ru", size, battery, alarm = farAway, missed = alexandra),
                            Shown(filled.copy(theme = theme), "en", size, battery, alarm = farAway),
                        )
                    }
                }
            }

        for (case in cases) {
            show(case)
            val screen = compose.onRoot().fetchSemanticsNode().boundsInRoot
            val texts = texts()
            assertTrue("$case shows ${texts.size} texts", texts.size >= names.size + 2)
            for (node in texts) {
                val text = node.config[SemanticsProperties.Text]
                assertEquals("$text is cut off in $case", false, node.textLayout().hasVisualOverflow)
                assertTrue("$text leaves the screen in $case", screen.contains(node.boundsInRoot.topLeft))
                assertTrue("$text leaves the screen in $case", node.boundsInRoot.bottom <= screen.bottom)
            }
        }
    }

    @Test
    fun writesExtremelyLarge() {
        show(Shown(filled, language = "ru"))

        val sizes = texts().associate { it.config[SemanticsProperties.Text].single().text to lineHeight(it.textLayout()) }

        assertTrue("$sizes", sizes.getValue("20:58") >= 120)
        assertTrue("$sizes", sizes.getValue("7:30") >= 50)
        for (name in names) {
            assertTrue("$name in $sizes", sizes.getValue(name) >= 40)
        }
    }

    @Test
    fun asksForTheChargerBelowTheAlarmAndTheBattery() {
        show(Shown(filled, language = "ru", battery = Battery(percent = 20, charging = false)))

        for (text in listOf("20:58", "7:30", "20%", "Зарядите телефон")) {
            compose.onNodeWithText(text, useUnmergedTree = true).assertIsDisplayed()
        }
    }

    /** They are found by their places. */
    @Test
    fun theTilesStayWhereTheyAreWhateverTheHeaderShows() {
        fun places() = names.map { compose.onNodeWithText(it).fetchSemanticsNode().boundsInRoot }
        val shown = Shown(filled, "ru", battery = Battery(80, charging = false))
        show(shown)
        val usual = places()

        for (other in listOf(
            shown.copy(missed = alexandra),
            shown.copy(battery = Battery(5, charging = false)),
            shown.copy(alarm = null),
        )) {
            show(other)
            assertEquals(usual, places())
        }
    }

    /** A finger that aims at the clock may land below it. */
    @Test
    fun theWholeHeaderIsTappedLikeTheClock() {
        show(Shown(filled, "ru", battery = Battery(80, charging = true)))
        compose.onNodeWithText("20:58").performClick()
        compose.onNodeWithContentDescription("Заряд 80%", substring = true).performClick()
        compose.runOnIdle { assertEquals(2, clockTaps) }

        show(Shown(filled, "ru", battery = Battery(5, charging = false)))
        compose.onNodeWithText("Зарядите телефон").performClick()
        compose.runOnIdle { assertEquals(3, clockTaps) }
    }

    @Test
    fun onlyTheAlarmAndAMissedCallHaveATapOfTheirOwn() {
        show(Shown(filled, "ru", missed = alexandra))

        alarm("Будильник завтра в 7:30").performClick()
        compose.runOnIdle { assertEquals(listOf(0, 1, 0), listOf(clockTaps, alarmTaps, missedTaps)) }

        missedCall().performClick()
        compose.runOnIdle { assertEquals(listOf(0, 1, 1), listOf(clockTaps, alarmTaps, missedTaps)) }
    }

    /** Only the clock itself leads to the settings. */
    @Test
    fun aLongPressBelowTheClockIsATap() {
        show(Shown(filled, "ru"))

        compose.onNodeWithContentDescription("Заряд 100%").performTouchInput {
            down(center)
            advanceEventTime(HOLD_MILLIS + 500)
            up()
        }

        compose.runOnIdle { assertEquals(1 to 0, clockTaps to holds) }
    }

    /** It is not on the screen, and the app says it only without a screen reader. */
    @Test
    fun aScreenReaderFindsTheWeekdayOnTheClock() {
        show(Shown(filled, "ru"))

        compose.onNodeWithText("20:58").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "среда"))
    }

    /** The app is silent with a screen reader, so a tap would do nothing. */
    @Test
    fun aScreenReaderIsNotOfferedTheTapOnTheHeader() {
        show(Shown(filled, "ru"))

        for (node in listOf(compose.onNodeWithText("20:58"), compose.onNodeWithContentDescription("Заряд 100%"))) {
            node.assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick))
        }
        alarm("Будильник завтра в 7:30").assert(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick))
    }

    @Test
    fun aMissedCallStandsBelowTheAlarmAndTheBatteryAndHidesOnlyTheWarning() {
        for (percent in listOf(80, 5)) {
            show(Shown(filled, "ru", battery = Battery(percent, charging = false), missed = alexandra))

            for (text in listOf("20:58", "7:30", "$percent%", "Александра")) {
                compose.onNodeWithText(text, useUnmergedTree = true).assertIsDisplayed()
            }
            compose.onNodeWithText("Зарядите телефон").assertDoesNotExist()
            val alarm = alarm("Будильник завтра в 7:30").fetchSemanticsNode().boundsInRoot
            val missed = missedCall().fetchSemanticsNode().boundsInRoot
            assertTrue("$missed is not below $alarm", missed.top > alarm.bottom)
        }
    }

    /** Red like the header while the battery is low, where a white edge sets it off. */
    @Test
    fun aMissedCallIsAlwaysRedAndStandsOutFromTheHeader() {
        val red = Color(0xFFB00000)
        val cases =
            listOf(
                Triple(ThemeChoice.BLACK, 80, listOf(red, red, Color.Black)),
                Triple(ThemeChoice.WHITE, 80, listOf(red, red, Color.White)),
                Triple(ThemeChoice.BLACK, 5, listOf(Color.White, red, red)),
                Triple(ThemeChoice.WHITE, 5, listOf(Color.White, red, red)),
            )

        for ((theme, percent, colors) in cases) {
            show(Shown(filled.copy(theme = theme), "ru", battery = Battery(percent, charging = false), missed = alexandra))
            val row = missedCall().fetchSemanticsNode()
            val x =
                row.boundsInRoot.center.x
                    .toInt()
            val top = row.boundsInRoot.top.toInt()
            val inside = with(row.layoutInfo.density) { 4.dp.roundToPx() }
            val pixels = compose.onRoot().captureToImage().toPixelMap()

            assertEquals("$theme at $percent%", colors, listOf(pixels[x, top + 2], pixels[x, top + inside], pixels[2, top + 2]))
        }
    }

    @Test
    fun writesTheNameOfAMissedCallLarge() {
        for (size in listOf(DpSize(360.dp, 640.dp), DpSize(412.dp, 915.dp))) {
            for (name in listOf("Ира", "Александра Константинова", "Анна Сергеевна Константинова", "Доктор Иванова", "+1 555 010 0123")) {
                show(Shown(filled, "ru", size, missed = Tile.Person(name, "555 0110")))

                val layout = compose.onNodeWithText(shortName(name), useUnmergedTree = true).fetchSemanticsNode().textLayout()
                assertEquals("$name is cut off on $size", false, layout.hasVisualOverflow)
                assertTrue("$name is ${lineHeight(layout)} dp high on $size", lineHeight(layout) >= 38)
            }
        }
    }

    /** Nothing else on the screen tells how to get to the settings. */
    @Test
    fun leadsToTheSettingsWhileThereIsNoTile() {
        for (size in listOf(DpSize(360.dp, 640.dp), DpSize(412.dp, 915.dp))) {
            show(Shown(language = "ru", size = size))

            assertEquals(
                false,
                compose
                    .onNodeWithText("Настроить")
                    .fetchSemanticsNode()
                    .textLayout()
                    .hasVisualOverflow,
            )
            compose.onNodeWithText("Настроить").performClick()
        }

        assertEquals(2, setUps)
        assertEquals(emptyList<Int>(), tapped)
    }

    /** Also without side screens, because the list of all apps leads back here. */
    @Test
    fun aScreenReaderSaysTheNameOfTheScreen() {
        show(Shown(filled, "ru"))

        compose.onNode(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "Главный экран")).assertExists()
    }

    @Test
    fun anEmptyTileIsBlankAndInert() {
        for (tile in listOf(1, 13)) {
            show(Shown(LauncherConfig().withTile(tile) { Tile.Person("Аня", "555 0100") }, "ru"))

            compose.onNodeWithText("Настроить").assertDoesNotExist()
            compose.onAllNodesWithContentDescription("Добавить").assertCountEquals(0)
            compose.onRoot().performTouchInput { click(percentOffset(0.25f, 0.9f)) }
        }

        compose.waitForIdle()
        assertEquals(emptyList<Int>(), tapped)
    }

    @Test
    fun tellsWhichTileWasTapped() {
        show(Shown(filled))

        for (name in listOf("Врач", "Миша")) compose.onNodeWithText(name).performClick()

        assertEquals(listOf(3, 1), tapped)
    }

    /** Clock, battery and missed calls stay on the main screen, and the tiles beside it are as large as those on it. */
    @Test
    fun aSideScreenHasEightTilesAndNoClock() {
        val sideNames = listOf("Дочь", "Борис") + names
        val people = sideNames.map { Tile.Person(it, "555 0100") }
        val sides = LauncherConfig(leftTiles = people, rightTiles = people, setupDone = true)
        for (page in listOf(HomePage.LEFT, HomePage.RIGHT)) {
            for (size in listOf(DpSize(360.dp, 640.dp), DpSize(412.dp, 915.dp))) {
                show(Shown(filled, "ru", size))
                val onMain = tileHeight("Аня")

                show(Shown(sides, "ru", size, Battery(5, charging = false), missed = alexandra, page = page))

                assertEquals(sideNames, texts().map { it.config[SemanticsProperties.Text].single().text })
                for (node in texts()) assertEquals(false, node.textLayout().hasVisualOverflow)
                for (name in sideNames) assertTrue("$name on $size", tileHeight(name) >= onMain)
            }
            for (name in listOf("Дочь", "Радио")) compose.onNodeWithText(name).performClick()
        }

        assertEquals(listOf(6, 13, 14, 21), tapped)
    }

    /** Slow fingers stay longer than the phone takes for a tap. */
    @Test
    fun aLongPressIsATapLikeAnyOther() {
        show(Shown(filled))

        compose.onNodeWithText("Миша").performTouchInput {
            down(center)
            advanceEventTime(4_000)
            up()
        }

        compose.runOnIdle { assertEquals(listOf(1), tapped) }
    }

    private fun alarm(phrase: String) = compose.onNodeWithContentDescription(phrase)

    /** A screen reader gets the whole name. */
    private fun missedCall() = compose.onNodeWithContentDescription("Пропущенный звонок: ${alexandra.label}")

    private var started = false

    private fun show(case: Shown) {
        shown = case
        if (!started) {
            started = true
            compose.setContent {
                val override =
                    DeviceConfigurationOverride.ForcedSize(shown.size) then
                        DeviceConfigurationOverride.FontScale(2f) then
                        DeviceConfigurationOverride.Locales(LocaleList(shown.language))
                val locale = Locale.forLanguageTag(shown.language)
                DeviceConfigurationOverride(override) {
                    HomeScreen(
                        config = shown.config,
                        page = shown.page,
                        header =
                            headerState(shown.now, shown.battery, locale, true, shown.missed)
                                .copy(alarm = shown.alarm?.let { alarmTime(it, shown.now, locale, true) }),
                        images = images,
                        actions =
                            HomeActions(
                                HeaderActions({ clockTaps++ }, { holds++ }, { alarmTaps++ }, { missedTaps++ }),
                                { setUps++ },
                                { null },
                            ) { tapped += it },
                    )
                }
            }
        }
        compose.waitForIdle()
    }

    private fun somethingIsBetweenTheBatteryAnd(level: String): Boolean {
        val row = compose.onNodeWithContentDescription("Заряд $level", substring = true).fetchSemanticsNode()
        val text = compose.onNodeWithText(level, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val icon = with(row.layoutInfo.density) { 21.dp.toPx() }
        val pixels = compose.onRoot().captureToImage().toPixelMap()
        val y =
            row.boundsInRoot.center.y
                .toInt()
        return ((row.boundsInRoot.left + icon).toInt() until text.left.toInt()).any { pixels[it, y] != pixels[2, y] }
    }

    private fun tileHeight(name: String) =
        compose
            .onNodeWithText(name)
            .fetchSemanticsNode()
            .size.height

    private fun texts(): List<SemanticsNode> =
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true).fetchSemanticsNodes()

    private fun lineHeight(layout: TextLayoutResult): Float =
        with(layout.layoutInput.density) {
            layout.size.height
                .toDp()
                .value
        }
}
