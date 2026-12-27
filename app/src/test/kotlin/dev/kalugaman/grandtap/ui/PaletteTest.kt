package dev.kalugaman.grandtap.ui

import androidx.compose.ui.graphics.Color
import dev.kalugaman.grandtap.config.ThemeChoice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

class PaletteTest {
    @Test
    fun `every pair of text and background has a contrast of at least 7 to 1`() {
        for (theme in ThemeChoice.entries) {
            val palette = theme.palette
            val pairs =
                (palette.tiles + palette.go + palette.leave).map { palette.onTile to it } + (palette.foreground to palette.background) +
                    (OnAlert to Alert)

            for ((text, background) in pairs) {
                val contrast = contrast(text, background)
                assertTrue("$theme: $text on $background is $contrast", contrast >= 7.0)
            }
        }
    }

    @Test
    fun `every theme gives each of the six tiles its own colour`() {
        for (theme in ThemeChoice.entries) {
            assertEquals(
                6,
                theme.palette.tiles
                    .toSet()
                    .size,
            )
        }
    }

    /** The user knows a tile by its place and colour, so the two together must not mean somebody else on another screen. */
    @Test
    fun `no place has the same colour on two screens`() {
        for (theme in ThemeChoice.entries) {
            val palette = theme.palette
            val tiles = List(22) { palette.tile(it) }
            val main = tiles.take(6)
            val (left, right) = tiles.drop(6).chunked(8)

            assertEquals(palette.tiles, main)
            for (side in listOf(left, right)) assertEquals(palette.tiles.toSet(), side.toSet())
            for (place in 0..1) assertNotEquals("Place $place of the first row in $theme", left[place], right[place])
            // The main screen has its clock where the others have their first row.
            for (place in 0..5) {
                assertEquals("Place $place below it in $theme", 3, setOf(main[place], left[place + 2], right[place + 2]).size)
            }
        }
    }

    @Test
    fun `only the main screen has its first colour at the top left`() {
        for (theme in ThemeChoice.entries) {
            assertEquals(listOf(0), listOf(0, 6, 14).filter { theme.palette.tile(it) == theme.palette.tiles.first() })
        }
    }

    // WCAG 2.1 contrast ratio.
    private fun contrast(
        one: Color,
        other: Color,
    ): Double {
        val (light, dark) = listOf(luminance(one), luminance(other)).sortedDescending()
        return (light + 0.05) / (dark + 0.05)
    }

    private fun luminance(color: Color): Double = 0.2126 * linear(color.red) + 0.7152 * linear(color.green) + 0.0722 * linear(color.blue)

    private fun linear(channel: Float): Double = if (channel <= 0.03928f) channel / 12.92 else ((channel + 0.055) / 1.055).pow(2.4)
}
