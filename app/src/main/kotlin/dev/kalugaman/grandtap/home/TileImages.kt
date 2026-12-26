package dev.kalugaman.grandtap.home

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import dev.kalugaman.grandtap.config.TILE_COUNT
import dev.kalugaman.grandtap.config.Tile
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private const val ICON_PIXELS = 432

/** Loads the pictures of tiles; null when there is none, so the tile draws its own. */
class TileImages(
    private val context: Context,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val recent = LruCache<Tile, ImageBitmap>(HomePage.withTiles.size * TILE_COUNT)

    /** The picture as it was last loaded, so that a tile that comes back to the screen does not flash. */
    fun recent(tile: Tile): ImageBitmap? = recent[tile]

    suspend fun load(tile: Tile): ImageBitmap? {
        val picture =
            when (tile) {
                is Tile.Person -> tile.photoFile?.let { photo(it) }
                is Tile.App -> icon(tile, ICON_PIXELS)
                is Tile.StockLauncher, is Tile.AllApps, Tile.Empty -> null
            }
        if (picture == null) recent.remove(tile) else recent.put(tile, picture)
        return picture
    }

    /** For a list of apps, which would push the pictures of the tiles out of [recent]. */
    suspend fun icon(
        app: Tile.App,
        pixels: Int,
    ): ImageBitmap? =
        withContext(io) {
            val packages = context.packageManager
            // An update may rename the activity that the tile remembers.
            val icon =
                iconOrNull { packages.getActivityIcon(ComponentName(app.packageName, app.activityName)) }
                    ?: iconOrNull { packages.getApplicationIcon(app.packageName) }
            icon?.toBitmap(pixels, pixels)?.asImageBitmap()
        }

    private fun iconOrNull(find: () -> Drawable): Drawable? =
        try {
            find()
        } catch (ignored: PackageManager.NameNotFoundException) {
            null
        }

    private suspend fun photo(name: String): ImageBitmap? =
        withContext(io) { BitmapFactory.decodeFile(File(context.filesDir, name).path)?.asImageBitmap() }
}
