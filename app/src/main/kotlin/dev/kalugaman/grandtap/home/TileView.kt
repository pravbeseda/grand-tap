package dev.kalugaman.grandtap.home

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.kalugaman.grandtap.R
import dev.kalugaman.grandtap.config.Tile
import dev.kalugaman.grandtap.ui.BigText
import dev.kalugaman.grandtap.ui.readOnReturn

private const val PICTURE_SHARE = 0.7f
val TileShape = RoundedCornerShape(20.dp)

/** An empty tile offers to be filled. */
@Composable
fun TileView(
    tile: Tile,
    color: Color,
    onColor: Color,
    images: TileImages,
    modifier: Modifier = Modifier,
) {
    val shape = modifier.clip(TileShape).background(color)
    when (tile) {
        Tile.Empty -> {
            Box(shape) { Symbol(R.drawable.ic_add, onColor, description = stringResource(R.string.add_tile)) }
        }

        is Tile.Person -> {
            LabelledTile(tile.label, onColor, shape) {
                val photo by picture(tile, images)
                Drawing(photo ?: Picture.Symbol(R.drawable.ic_person), onColor)
            }
        }

        is Tile.App -> {
            LabelledTile(tile.label, onColor, shape) {
                val icon by picture(tile, images)
                icon?.let { Drawing(it, onColor) }
            }
        }

        is Tile.AllApps -> {
            SymbolTile(tile, R.drawable.ic_apps, onColor, shape)
        }

        is Tile.StockLauncher -> {
            SymbolTile(tile, R.drawable.ic_phone, onColor, shape)
        }

        is Tile.Flashlight -> {
            SymbolTile(tile, R.drawable.ic_flashlight, onColor, shape)
        }

        is Tile.Settings -> {
            SymbolTile(tile, R.drawable.ic_settings, onColor, shape)
        }
    }
}

@Composable
private fun SymbolTile(
    tile: Tile,
    @DrawableRes symbol: Int,
    onColor: Color,
    modifier: Modifier,
) = LabelledTile(tile.label, onColor, modifier) { Drawing(Picture.Symbol(symbol), onColor) }

@Composable
private fun Drawing(
    picture: Picture,
    onColor: Color,
) {
    val belowTheEdge = Modifier.padding(top = 8.dp)
    when (picture) {
        is Picture.Photo -> Image(picture.image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        is Picture.Icon -> Image(picture.image, null, belowTheEdge.fillMaxSize())
        is Picture.Symbol -> Symbol(picture.drawable, onColor, belowTheEdge)
    }
}

/** Never the picture of the tile that was here before: a photo above the name of somebody else could lead to a wrong call. */
@Composable
private fun picture(
    tile: Tile,
    images: TileImages,
) = key(tile) { readOnReturn(images.recent(tile)) { images.load(tile) } }

@Composable
private fun LabelledTile(
    label: String,
    onColor: Color,
    modifier: Modifier = Modifier,
    picture: @Composable () -> Unit,
) {
    Column(modifier.semantics(mergeDescendants = true) {}) {
        Box(Modifier.weight(PICTURE_SHARE).fillMaxWidth()) { picture() }
        BigText(label, onColor, Modifier.weight(1 - PICTURE_SHARE).fillMaxWidth().padding(horizontal = 6.dp))
    }
}

@Composable
fun Symbol(
    @DrawableRes drawable: Int,
    color: Color,
    modifier: Modifier = Modifier,
    description: String? = null,
) {
    Image(
        painter = painterResource(drawable),
        contentDescription = description,
        modifier = modifier.fillMaxSize(),
        colorFilter = ColorFilter.tint(color),
    )
}
