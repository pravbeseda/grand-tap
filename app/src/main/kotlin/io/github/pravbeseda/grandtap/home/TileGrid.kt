package io.github.pravbeseda.grandtap.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.pravbeseda.grandtap.config.LauncherConfig
import io.github.pravbeseda.grandtap.config.Tile
import io.github.pravbeseda.grandtap.ui.palette

private const val COLUMNS = 2
val TileGap = 8.dp

/** Six tiles in the colours of the theme. Without [onFilledTile] only the empty ones react. */
@Composable
fun TileGrid(
    config: LauncherConfig,
    images: TileImages,
    onEmptyTile: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onFilledTile: ((Int) -> Unit)? = null,
) {
    val palette = config.theme.palette
    Column(modifier, verticalArrangement = Arrangement.spacedBy(TileGap)) {
        config.tiles.withIndex().chunked(COLUMNS).forEach { row ->
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(TileGap)) {
                row.forEach { (index, tile) ->
                    val cell = Modifier.weight(1f).fillMaxHeight()
                    val onTap = if (tile == Tile.Empty) onEmptyTile else onFilledTile
                    if (tile == Tile.Empty && config.setupDone) {
                        Spacer(cell)
                    } else {
                        val tappable = if (onTap == null) cell else cell.clip(TileShape).clickable(role = Role.Button) { onTap(index) }
                        TileView(tile, palette.tiles[index], palette.onTile, images, tappable)
                    }
                }
            }
        }
    }
}
