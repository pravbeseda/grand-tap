package io.github.pravbeseda.grandtap.settings

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.performClick

private val ThreeDigits = Regex(".*\\d \\d \\d")

val showsTheCode =
    SemanticsMatcher("shows the code") { node ->
        node.config
            .getOrNull(SemanticsProperties.Text)
            .orEmpty()
            .any { ThreeDigits.matches(it.text) }
    }

fun ComposeTestRule.codeOnTheScreen(): String =
    onNode(showsTheCode)
        .fetchSemanticsNode()
        .config[SemanticsProperties.Text]
        .single()
        .text
        .filter(Char::isDigit)

fun ComposeTestRule.typeDigit(digit: Char) {
    onNode(hasText(digit.toString()) and hasClickAction()).performClick()
    waitForIdle()
}
