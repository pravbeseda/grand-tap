package io.github.pravbeseda.grandtap.home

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
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.pravbeseda.grandtap.R
import io.github.pravbeseda.grandtap.config.Tile
import io.github.pravbeseda.grandtap.ui.BigText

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
                photo?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                    ?: Symbol(R.drawable.ic_person, onColor, Modifier.padding(top = 8.dp))
            }
        }

        is Tile.App -> {
            LabelledTile(tile.label, onColor, shape) {
                val icon by picture(tile, images)
                icon?.let { Image(it, null, Modifier.fillMaxSize().padding(top = 8.dp)) }
            }
        }
    }
}

@Composable
private fun picture(
    tile: Tile,
    images: TileImages,
) = produceState<ImageBitmap?>(initialValue = null, tile, images) { value = images.load(tile) }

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
private fun Symbol(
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
