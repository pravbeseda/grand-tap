package io.github.pravbeseda.grandtap.settings

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.then
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.pravbeseda.grandtap.config.ThemeChoice
import io.github.pravbeseda.grandtap.textLayout
import io.github.pravbeseda.grandtap.ui.palette
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GatePageTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<String>()

    @Test
    fun opensOnlyAfterTheLastDigitOfTheCode() {
        show()
        val code = compose.codeOnTheScreen()

        code.take(2).forEach(compose::typeDigit)
        assertEquals(emptyList<String>(), events)
        compose.typeDigit(code.last())

        assertEquals(listOf("open"), events)
    }

    @Test
    fun goesHomeAfterAWrongDigit() {
        show()

        compose.typeDigit(if (compose.codeOnTheScreen().first() == '5') '6' else '5')

        assertEquals(listOf("close"), events)
    }

    @Test
    fun goesHomeByTheHugeButton() {
        show()

        compose.onNodeWithText("Домой").performClick()

        assertEquals(listOf("close"), events)
    }

    @Test
    fun fitsAPhoneOnItsSide() {
        show(DpSize(640.dp, 360.dp))

        val texts = compose.onAllNodes(hasText("", substring = true), useUnmergedTree = true).fetchSemanticsNodes()
        assertEquals(12, texts.size)
        for (node in texts) {
            assertEquals("${node.config[SemanticsProperties.Text]} is cut off", false, node.textLayout().hasVisualOverflow)
        }
    }

    private fun show(size: DpSize = DpSize(360.dp, 640.dp)) {
        compose.setContent {
            val override = DeviceConfigurationOverride.ForcedSize(size) then DeviceConfigurationOverride.Locales(LocaleList("ru"))
            DeviceConfigurationOverride(override) {
                GatePage(ThemeChoice.BLACK.palette, onOpen = { events += "open" }, onClose = { events += "close" })
            }
        }
    }
}
