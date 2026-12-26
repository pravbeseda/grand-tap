package dev.kalugaman.grandtap.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import dev.kalugaman.grandtap.config.Tile

private val Loaded = 72.dp

/** The icon of an app in a list, empty until it is loaded. */
@Composable
fun AppIcon(
    app: Tile.App,
    images: TileImages,
    modifier: Modifier = Modifier,
) {
    val pixels = with(LocalDensity.current) { Loaded.roundToPx() }
    val icon by produceState<ImageBitmap?>(initialValue = null, app) { value = images.icon(app, pixels) }
    Box(modifier) { icon?.let { Image(it, contentDescription = null, Modifier.fillMaxSize()) } }
}
