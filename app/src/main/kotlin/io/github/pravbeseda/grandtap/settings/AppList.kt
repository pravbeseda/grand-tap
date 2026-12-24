package io.github.pravbeseda.grandtap.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import io.github.pravbeseda.grandtap.config.Tile
import io.github.pravbeseda.grandtap.home.InstalledApps
import io.github.pravbeseda.grandtap.home.TileImages

private val IconSize = 48.dp

/** Every app of the phone: to put one on a tile, and to open the ones that have no tile. */
@Composable
fun AppList(
    title: String,
    apps: InstalledApps,
    images: TileImages,
    onApp: (Tile.App) -> Unit,
) {
    val all by produceState(initialValue = emptyList<Tile.App>()) { value = apps.list() }
    SettingsPage(title) {
        items(all) { app ->
            ListItem(onClick = { onApp(app) }, leadingContent = { AppIcon(app, images) }) { Text(app.label) }
        }
    }
}

@Composable
private fun AppIcon(
    app: Tile.App,
    images: TileImages,
) {
    val pixels = with(LocalDensity.current) { IconSize.roundToPx() }
    val icon by produceState<ImageBitmap?>(initialValue = null, app) { value = images.load(app, pixels) }
    Box(Modifier.size(IconSize)) { icon?.let { Image(it, contentDescription = null) } }
}
