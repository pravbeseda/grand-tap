package io.github.pravbeseda.grandtap.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

private val Smallest = 12.sp
private val Largest = 300.sp
private val Step = 1.sp

/** One line of text, as large as the space allows. */
@Composable
fun BigText(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    alignment: Alignment = Alignment.Center,
) {
    Box(modifier, contentAlignment = alignment) {
        BasicText(
            text = text,
            style = TextStyle(color = color, fontWeight = FontWeight.Bold, lineHeight = 1.em),
            maxLines = 1,
            softWrap = false,
            autoSize = TextAutoSize.StepBased(Smallest, Largest, Step),
        )
    }
}
