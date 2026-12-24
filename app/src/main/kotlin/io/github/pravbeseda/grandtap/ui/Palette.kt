package io.github.pravbeseda.grandtap.ui

import androidx.compose.ui.graphics.Color
import io.github.pravbeseda.grandtap.config.ThemeChoice

/** The colours of one theme. Tiles go left to right, top to bottom. */
class Palette(
    val background: Color,
    val foreground: Color,
    val onTile: Color,
    val tiles: List<Color>,
)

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
    )

val ThemeChoice.palette: Palette
    get() =
        when (this) {
            ThemeChoice.BLACK -> BlackPalette
            ThemeChoice.WHITE -> WhitePalette
        }
