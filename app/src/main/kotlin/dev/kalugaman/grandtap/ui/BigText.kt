package dev.kalugaman.grandtap.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

private val Smallest = 12.sp
private val Largest = 300.sp
private val Step = 1.sp

/**
 * Text as large as the space allows, on one line unless it has a line break of its own. The system font scale has nothing to add
 * and could only break the layout.
 */
@Composable
fun BigText(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    alignment: Alignment = Alignment.Center,
) {
    val align = if (alignment == Alignment.CenterStart) TextAlign.Start else TextAlign.Center
    CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 1f)) {
        Box(modifier, contentAlignment = alignment) {
            BasicText(
                text = text,
                style = TextStyle(color = color, fontWeight = FontWeight.Bold, textAlign = align, lineHeight = 1.em),
                softWrap = false,
                autoSize = TextAutoSize.StepBased(Smallest, Largest, Step),
            )
        }
    }
}
