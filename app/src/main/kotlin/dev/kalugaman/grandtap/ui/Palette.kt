package dev.kalugaman.grandtap.ui

import androidx.compose.ui.graphics.Color
import dev.kalugaman.grandtap.config.ThemeChoice

/** The colours of one theme. Tiles go left to right, top to bottom. */
class Palette(
    val background: Color,
    val foreground: Color,
    val onTile: Color,
    val tiles: List<Color>,
    /** Buttons with text in the colour of [onTile]: one that calls, and one that only leaves. */
    val go: Color,
    val leave: Color,
)

/**
 * The colours of the main, the left and the right screen. No place has the same one twice, and only the main screen has the first
 * one at the top left: the user knows a tile by its place and colour, and may not have noticed that the screen has changed.
 */
private val tileColors = listOf(0, 1, 2, 3, 4, 5) + listOf(5, 3, 1, 2, 3, 4, 5, 0) + listOf(1, 0, 2, 3, 4, 5, 0, 1)

fun Palette.tile(index: Int): Color = tiles[tileColors[index]]

val Alert = Color(0xFFB00000)
val OnAlert = Color.White

private val BlackPalette =
    Palette(
        background = Color.Black,
        foreground = Color.White,
        onTile = Color.Black,
        tiles =
            listOf(
                Color(0xFFFFD60A),
                Color(0xFF5CD6FF),
                Color(0xFF6EE77A),
                Color(0xFFFFFFFF),
                Color(0xFFFF9F45),
                Color(0xFFFF9AD0),
            ),
        go = Color(0xFF6EE77A),
        leave = Color(0xFFBDBDBD),
    )

private val WhitePalette =
    Palette(
        background = Color.White,
        foreground = Color.Black,
        onTile = Color.White,
        tiles =
            listOf(
                Color(0xFF0B3D91),
                Color(0xFF8A1020),
                Color(0xFF0B5A2A),
                Color(0xFF5B1A8B),
                Color(0xFF1C1C1C),
                Color(0xFF7A3300),
            ),
        go = Color(0xFF0B5A2A),
        leave = Color(0xFF4A4A4A),
    )

val ThemeChoice.palette: Palette
    get() =
        when (this) {
            ThemeChoice.BLACK -> BlackPalette
            ThemeChoice.WHITE -> WhitePalette
        }
