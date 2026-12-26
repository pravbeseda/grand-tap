package dev.kalugaman.grandtap.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.kalugaman.grandtap.config.LauncherConfig
import dev.kalugaman.grandtap.config.Tile
import dev.kalugaman.grandtap.ui.palette
import dev.kalugaman.grandtap.ui.tile

private const val COLUMNS = 2
val TileGap = 8.dp

/** The six tiles of one screen in the colours of the theme. The empty ones can only be filled in the settings. */
@Composable
fun TileGrid(
    config: LauncherConfig,
    page: HomePage,
    images: TileImages,
    showsEmpty: Boolean,
    onTile: (Int) -> Unit,
) {
    val palette = config.theme.palette
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(TileGap)) {
        page.tiles.zip(config.allTiles.slice(page.tiles)).chunked(COLUMNS).forEach { row ->
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(TileGap)) {
                row.forEach { (index, tile) ->
                    val cell = Modifier.weight(1f).fillMaxHeight()
                    if (tile == Tile.Empty && !showsEmpty) {
                        Spacer(cell)
                    } else {
                        val tappable = cell.clip(TileShape).clickable(role = Role.Button) { onTile(index) }
                        TileView(tile, palette.tile(index), palette.onTile, images, tappable)
                    }
                }
            }
        }
    }
}
