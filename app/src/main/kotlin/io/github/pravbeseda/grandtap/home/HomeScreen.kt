package io.github.pravbeseda.grandtap.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.pravbeseda.grandtap.config.LauncherConfig
import io.github.pravbeseda.grandtap.config.Tile
import io.github.pravbeseda.grandtap.ui.Palette
import io.github.pravbeseda.grandtap.ui.palette

private const val COLUMNS = 2
private const val HEADER_SHARE = 0.27f
private val Gap = 8.dp

@Composable
fun HomeScreen(
    config: LauncherConfig,
    header: HeaderState,
    images: TileImages,
) {
    val palette = config.theme.palette
    val insets = WindowInsets.navigationBars.union(WindowInsets.displayCutout)

    // Text already fills its space, so the system font scale has nothing to add and could only break the layout.
    CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 1f)) {
        Column(Modifier.fillMaxSize().background(palette.background)) {
            Header(header, palette, insets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal), Modifier.weight(HEADER_SHARE))
            TileGrid(
                config = config,
                palette = palette,
                images = images,
                modifier =
                    Modifier
                        .weight(1 - HEADER_SHARE)
                        .windowInsetsPadding(insets.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                        .padding(Gap),
            )
        }
    }
}

@Composable
private fun TileGrid(
    config: LauncherConfig,
    palette: Palette,
    images: TileImages,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Gap)) {
        config.tiles.zip(palette.tiles).chunked(COLUMNS).forEach { row ->
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(Gap)) {
                row.forEach { (tile, color) ->
                    val cell = Modifier.weight(1f).fillMaxHeight()
                    if (tile == Tile.Empty && config.setupDone) Spacer(cell) else TileView(tile, color, palette.onTile, images, cell)
                }
            }
        }
    }
}
